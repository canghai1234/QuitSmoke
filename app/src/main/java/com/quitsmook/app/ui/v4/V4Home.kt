package com.quitsmook.app.ui.v4

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.Checkin
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatMoney
import com.quitsmook.app.ui.util.formatNumber
import com.quitsmook.app.ui.v3.V3QuickCheckinSheet
import com.quitsmook.app.ui.v3.v3Clock
import com.quitsmook.app.ui.v3.v3DateTime
import com.quitsmook.app.ui.v3.v3Duration
import com.quitsmook.app.ui.v3.v3Time
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

/**
 * V4 domain model:
 *  - a lapse resets only "this run", never the accumulated smoke-free days;
 *  - cravings are not an early-phase phenomenon; the craving action stays
 *    visible forever, and the surrounding copy says so.
 */
@Composable
fun V4HomeScreen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val palette = LocalQuitPalette.current
    val snapshot = vm.snapshot
    val overview = snapshot.overview
    val now = vm.now
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val todayStr = today.toString()
    val todayRecord = remember(vm.dataRevision, todayStr) { vm.repository.getCheckin(todayStr) }
    val planned = overview.anchor > now
    val elapsed = if (overview.anchor > 0 && now > overview.anchor) now - overview.anchor else 0L
    val extraDays = if (overview.anchor > 0 && now >= overview.anchor) max(0L, now - overview.savedAt) / 86400.0 else 0.0
    val lifetimeDays = overview.totalDays
    val liveMoney = overview.moneySaved + extraDays * overview.dailySaving
    val liveCount = overview.cigarettesAvoided + (extraDays * snapshot.dailyCigarettes).toLong()
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var notice by rememberSaveable { mutableStateOf<String?>(null) }
    var undoAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(5000)
            notice = null
            undoAction = null
        }
    }

    fun recordUndo(previous: Checkin?) {
        undoAction = {
            if (previous == null || previous.createdAt == 0L) vm.deleteCheckin(todayStr)
            else vm.saveCheckin(previous.date, previous.smoked, previous.count, previous.mood, previous.cravingLevel, previous.note)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding()
            .padding(horizontal = 24.dp).padding(top = 12.dp, bottom = 28.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    today.format(DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text("今天", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            }
            if (!planned) {
                Text("只过今天", style = MaterialTheme.typography.labelMedium, color = palette.success)
            }
        }
        Spacer(Modifier.height(26.dp))

        if (planned) {
            Text("准备中", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text("${v3DateTime(overview.anchor)} 出发", style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(5.dp))
            Text("还有 ${v3Duration(overview.anchor - now)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
            V4Card(onClick = { onNavigate("plan") }) {
                Text("出发前，不用把一切准备好。", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("可以先设一个提醒，或者写一句出发时想看到的话。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Text("查看计划  →", style = MaterialTheme.typography.labelLarge, color = palette.success)
            }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = { onNavigate("reminder") }) { Text("设一个出发提醒") }
        } else {
            Text("累计无烟", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            if (lifetimeDays > 0) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("$lifetimeDays", fontSize = 60.sp, lineHeight = 64.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                    Text(" 天", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 9.dp))
                }
            } else {
                Text("刚刚起步", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(4.dp))
            when {
                elapsed <= 0L -> Text("这一次，从今天起", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                todayRecord?.smoked == true -> Text("这一次，从 ${v3Time(overview.anchor)} 重新开始", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> Text("这一次 · ${runWords(elapsed)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (elapsed > 0 && todayRecord?.smoked != true) {
                Spacer(Modifier.height(2.dp))
                Text(v3Clock(elapsed), style = MaterialTheme.typography.labelMedium, color = palette.success)
            }
            if (liveCount > 0 || liveMoney > 0.5) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "少吸约 ${formatNumber(liveCount)} 支 · 按你的估算省下 ${formatMoney(liveMoney, 0)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(26.dp))
            when {
                todayRecord == null -> {
                    Text("今天抽了吗？", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(3.dp))
                    Text("只记真实的，不评判。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(13.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val result = vm.quickCheckin()
                                if (result.isSuccess) {
                                    recordUndo(null)
                                    notice = "今天无烟，已记下。"
                                } else notice = result.exceptionOrNull()?.message ?: "没有记上，请稍后再试。"
                            },
                            modifier = Modifier.weight(1f).height(54.dp),
                            shape = RoundedCornerShape(18.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
                        ) { Text("没抽", fontWeight = FontWeight.SemiBold) }
                        OutlinedButton(
                            onClick = { showSheet = true },
                            modifier = Modifier.weight(1f).height(54.dp),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) { Text("抽了", color = MaterialTheme.colorScheme.onSurface) }
                    }
                }
                todayRecord.smoked -> {
                    V4Card(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 15.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("今天记下 ${todayRecord.count} 支", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showSheet = true }) { Text("修改") }
                        }
                        Text("下一个不抽的时刻，从现在开始。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                else -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = palette.sage,
                        contentColor = palette.onSage,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(horizontal = 17.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, null, tint = palette.onSage, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("今天无烟，已记下。", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            TextButton(onClick = { showSheet = true }) { Text("修改", color = palette.onSage) }
                        }
                    }
                }
            }

            if (notice != null) {
                Spacer(Modifier.height(10.dp))
                Surface(shape = RoundedCornerShape(16.dp), color = palette.surfaceHigh, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(notice.orEmpty(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        if (undoAction != null) {
                            TextButton(onClick = {
                                val action = undoAction
                                undoAction = null
                                notice = null
                                action?.invoke()
                            }) { Text("撤销", style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Surface(
                onClick = { onNavigate("craving") },
                shape = RoundedCornerShape(24.dp),
                color = palette.accentContainer,
                contentColor = palette.onAccentContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Waves, null, tint = palette.onAccentContainer, modifier = Modifier.size(23.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("烟瘾来了？", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(2.dp))
                        Text("它可能在几周或几个月后突然回来。这很常见，不代表前功尽弃。", style = MaterialTheme.typography.bodySmall, color = palette.onAccentContainer.copy(alpha = 0.8f))
                    }
                    Icon(Icons.Rounded.ArrowForward, "打开烟瘾来袭页", tint = palette.onAccentContainer, modifier = Modifier.size(18.dp))
                }
            }

            Spacer(Modifier.height(24.dp))
            Text("不用想一辈子。先把今天过好。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (showSheet) {
        V3QuickCheckinSheet(
            vm = vm,
            date = todayStr,
            existing = todayRecord,
            onDismiss = { showSheet = false },
            onSaved = { previous ->
                showSheet = false
                recordUndo(previous)
                notice = "已保存今天的记录。"
            },
        )
    }
}

private fun runWords(seconds: Long): String {
    val s = max(0L, seconds)
    return when {
        s < 60 -> "刚刚开始"
        s < 3600 -> "${s / 60} 分钟"
        s < 86400 -> "${s / 3600} 小时 ${s % 3600 / 60} 分"
        else -> "${s / 86400} 天 ${s % 86400 / 3600} 小时"
    }
}
