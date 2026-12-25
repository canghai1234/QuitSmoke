package com.quitsmook.app.ui.v3

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.GOAL_ICONS
import com.quitsmook.app.data.GoalItem
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatMoney
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WishlistV3Screen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val goals = remember(vm.dataRevision) { vm.repository.getGoals() }
    val active = goals.filter { !it.isDone }
    val current = active.firstOrNull()
    val candidates = active.drop(1)
    val done = goals.filter { it.isDone }
    var editing by remember { mutableStateOf<GoalItem?>(null) }
    var showSheet by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        V3TopBar(title = "心愿清单", subtitle = "一次只把现在最想实现的，放在手边。", onBack = onBack)
        V3Banner("这里的进度来自“预计节省”，是估算，不是真实账户余额。")
        if (current == null) {
            QuitCard(contentPadding = PaddingValues(18.dp)) {
                Text("还没有现在的心愿", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("选一件想用省下的钱实现的小事。没有也没关系，先记下每天的进步。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("添加一个心愿", { editing = null; showSheet = true }, Modifier.fillMaxWidth())
            }
        } else {
            Text("现在的心愿", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            QuitCard(contentPadding = PaddingValues(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(current.icon.ifBlank { "🎁" }, fontSize = 34.sp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(current.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text("目标 ${formatMoney(current.amount, 0)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { editing = current; showSheet = true }) { Text("编辑") }
                }
                Spacer(Modifier.height(12.dp))
                ProgressLine(current.progress, height = 9.dp)
                Spacer(Modifier.height(6.dp))
                val doneNow = current.progress >= 0.999f
                Text(
                    if (doneNow) "已经攒够啦。可以实现了。"
                    else "预计已存到 ${formatMoney(current.saved, 0)} / ${formatMoney(current.amount, 0)}" + if (current.daysNeeded > 0) " · 按每天约省估算还差约 ${current.daysNeeded} 天" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (current.note.isNotBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(current.note, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(11.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    if (doneNow) PrimaryButton("实现这个心愿", {
                        val r = vm.completeGoal(current.id)
                        if (r.isSuccess) Toast.makeText(context, "心愿实现啦。再选下一个想实现的吧。", Toast.LENGTH_SHORT).show() else Toast.makeText(context, r.exceptionOrNull()?.message ?: "没有完成", Toast.LENGTH_SHORT).show()
                    }, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        val r = vm.deleteGoal(current.id)
                        if (r.isFailure) Toast.makeText(context, r.exceptionOrNull()?.message ?: "没有移除", Toast.LENGTH_SHORT).show()
                    }) { Text("移除", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
        }
        if (candidates.isNotEmpty()) {
            Text("还想实现", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            candidates.forEach { g ->
                QuitCard(contentPadding = PaddingValues(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(g.icon.ifBlank { "🎁" }, fontSize = 24.sp)
                        Spacer(Modifier.width(9.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("目标 ${formatMoney(g.amount, 0)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = { editing = g; showSheet = true }) { Text("编辑") }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        SoftButton("设为现在的心愿", {
                            val r = vm.setCurrentGoal(g.id)
                            if (r.isFailure) Toast.makeText(context, r.exceptionOrNull()?.message ?: "没有设为现在的心愿", Toast.LENGTH_SHORT).show()
                        }, height = 42.dp)
                        TextButton(onClick = { vm.deleteGoal(g.id) }) { Text("删除", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
        if (current != null) {
            TextButton(onClick = { editing = null; showSheet = true }, modifier = Modifier.fillMaxWidth()) { Text("＋ 添加心愿") }
        }
        if (done.isNotEmpty()) {
            Text("已经实现", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            done.forEach { g ->
                QuitCard(contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(g.icon.ifBlank { "🎁" }, fontSize = 22.sp)
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(g.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("已完成 · ${formatMoney(g.amount, 0)}" + (g.completedAt?.let { " · " + Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)) } ?: ""), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }

    if (showSheet) {
        GoalEditSheetV3(vm, editing, onDismiss = {
            showSheet = false
            editing = null
        })
    }
}

@Composable
private fun GoalEditSheetV3(vm: AppViewModel, existing: GoalItem?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var amount by rememberSaveable(existing?.id) { mutableStateOf(existing?.amount?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() }.orEmpty()) }
    var icon by rememberSaveable(existing?.id) { mutableStateOf(existing?.icon?.ifBlank { GOAL_ICONS.first() } ?: GOAL_ICONS.first()) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    QuitBottomSheet(onDismiss = onDismiss) {
        Column(Modifier.fillMaxWidth().heightIn(max = 700.dp).verticalScroll(rememberScrollState())) {
            SheetHeading(title = if (existing == null) "添加一个心愿" else "编辑心愿", subtitle = "只填名称和金额就能开始。没有优先级数字，只要选一个“现在最想要的”。")
            QuitTextField(title, { title = it.take(40); error = null }, label = "心愿名称", placeholder = "比如：一双舒服的跑鞋")
            Spacer(Modifier.height(10.dp))
            QuitTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' }.take(10); error = null }, label = "目标金额", suffix = "元", keyboardType = KeyboardType.Decimal)
            Spacer(Modifier.height(10.dp))
            Text("选一个图标", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                GOAL_ICONS.chunked(6).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        row.forEach { emoji ->
                            Box(
                                Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(if (icon == emoji) palette.accentContainer else palette.sage).border(1.dp, if (icon == emoji) palette.accent else palette.outlineSoft, RoundedCornerShape(14.dp)).clickable { icon = emoji },
                                contentAlignment = Alignment.Center,
                            ) { Text(emoji, fontSize = 23.sp) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            QuitTextField(note, { note = it.take(160) }, label = "想对自己说的一句话（可选）", singleLine = false, minLines = 2)
            error?.let { Spacer(Modifier.height(6.dp)); Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(if (existing == null) "保存心愿" else "保存修改", {
                val value = amount.toDoubleOrNull()
                if (title.trim().isEmpty()) error = "请写下心愿名称。"
                else if (value == null || !value.isFinite() || value < 0.01 || value > 100_000_000) error = "请输入 0.01 至 1 亿元之间的有效金额。"
                else {
                    val priority = existing?.priority ?: 1
                    val result = vm.saveGoal(existing?.id ?: 0L, title.trim(), icon, value, priority, note.trim())
                    if (result.isSuccess) {
                        Toast.makeText(context, "心愿已保存", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    } else error = result.exceptionOrNull()?.message ?: "心愿没有保存，请再试一次。"
                }
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
        }
    }
}

