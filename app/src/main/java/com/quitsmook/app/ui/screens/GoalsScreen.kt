package com.quitsmook.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.GOAL_ICONS
import com.quitsmook.app.data.GoalItem
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.EmptyState
import com.quitsmook.app.ui.components.InfoBanner
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SectionHeading
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatMoney
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GoalsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val palette = LocalQuitPalette.current
    val context = LocalContext.current
    val snapshot = vm.snapshot
    val goals = remember(vm.dataRevision, snapshot.updatedAt / 30) { vm.repository.getGoals(vm.now) }
    val active = goals.filter { !it.isDone }.sortedWith(compareBy<GoalItem> { it.priority }.thenBy { it.id })
    val done = goals.filter { it.isDone }
    var sheetOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<GoalItem?>(null) }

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
            title = "心愿清单",
            subtitle = "把省下的钱，留给值得期待的事。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        QuitCard(color = palette.goldSoft, border = false, contentPadding = androidx.compose.foundation.layout.PaddingValues(19.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(palette.gold.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.CardGiftcard, contentDescription = null, tint = palette.gold, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("预计可分配", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatMoney(snapshot.overview.moneySaved), style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "每天约新增 ${formatMoney(snapshot.overview.dailySaving)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        InfoBanner(
            icon = Icons.Rounded.Info,
            text = "已完成的心愿优先占用额度，其余按优先级依次分配。这里显示的是预计节省，不是你的实际账户余额。",
            background = MaterialTheme.colorScheme.surface,
        )
        Spacer(Modifier.height(16.dp))
        PrimaryButton(
            text = "添加一个心愿",
            onClick = {
                editing = null
                sheetOpen = true
            },
            icon = Icons.Rounded.Add,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(24.dp))
        SectionHeading(
            eyebrow = "LOOKING FORWARD",
            title = "正在靠近",
            subtitle = if (active.isNotEmpty()) "按优先级，把每一份节省放到梦想旁边。" else null,
        )
        Spacer(Modifier.height(11.dp))
        if (active.isEmpty()) {
            QuitCard {
                EmptyState(
                    icon = Icons.Rounded.CardGiftcard,
                    title = "还没有正在靠近的心愿",
                    text = "可以是一件小物、一顿好吃的，或一次很久没去的旅行。它不必昂贵，只要想到就会微笑。",
                )
            }
        } else {
            active.forEachIndexed { index, goal ->
                if (index > 0) Spacer(Modifier.height(11.dp))
                ActiveGoalCard(
                    goal = goal,
                    onClick = {
                        editing = goal
                        sheetOpen = true
                    },
                    onComplete = {
                        val result = vm.completeGoal(goal.id)
                        val message = result.exceptionOrNull()?.message ?: "心愿已达成，去享受它吧。"
                        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }

        if (done.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            SectionHeading(
                eyebrow = "ALREADY YOURS",
                title = "已经实现的小心愿",
                subtitle = "${done.size} 份给自己的礼物，已经抵达。",
            )
            Spacer(Modifier.height(11.dp))
            done.forEachIndexed { index, goal ->
                if (index > 0) Spacer(Modifier.height(9.dp))
                DoneGoalCard(goal)
            }
        }
    }

    if (sheetOpen) {
        GoalSheet(
            vm = vm,
            existing = editing,
            onDismiss = { sheetOpen = false },
            onSaved = {
                sheetOpen = false
                editing = null
            },
        )
    }
}

@Composable
private fun ActiveGoalCard(goal: GoalItem, onClick: () -> Unit, onComplete: () -> Unit) {
    val palette = LocalQuitPalette.current
    val complete = goal.progress >= 1f
    QuitCard(onClick = onClick, contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape).background(palette.goldSoft),
                contentAlignment = Alignment.Center,
            ) {
                Text(goal.icon.ifBlank { "🎁" }, fontSize = 22.sp)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(goal.title, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(2.dp))
                Text(
                    "目标 ${formatMoney(goal.amount, 0)} · 优先级 ${goal.priority}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = if (complete) palette.sage else palette.surfaceHigh,
                contentColor = if (complete) palette.onSage else palette.gold,
            ) {
                Text(
                    if (complete) "已攒够" else "${(goal.progress * 100).roundToInt()}%",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        ProgressLine(
            progress = goal.progress,
            color = if (complete) palette.success else palette.gold,
            height = 7.dp,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "已分配 ${formatMoney(goal.saved)} / ${formatMoney(goal.amount, 0)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                when {
                    complete -> "可以完成心愿了"
                    goal.daysNeeded >= 0 -> "预计 ${goal.daysNeeded} 天后攒够"
                    else -> "还差 ${formatMoney(goal.amount - goal.saved)}"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (complete) palette.success else palette.gold,
            )
        }
        if (goal.note.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(goal.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (complete) {
            Spacer(Modifier.height(11.dp))
            SoftButton(
                text = "完成这个心愿",
                onClick = onComplete,
                icon = Icons.Rounded.Check,
                modifier = Modifier.fillMaxWidth(),
                containerColor = palette.sage,
                contentColor = palette.onSage,
                height = 46.dp,
            )
        }
    }
}

@Composable
private fun DoneGoalCard(goal: GoalItem) {
    val palette = LocalQuitPalette.current
    QuitCard(
        color = palette.surfaceHigh,
        border = true,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 15.dp, vertical = 13.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape).background(palette.sage),
                contentAlignment = Alignment.Center,
            ) {
                Text(goal.icon.ifBlank { "🎁" }, fontSize = 20.sp)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(goal.title, style = MaterialTheme.typography.titleMedium)
                val date = goal.completedAt?.let {
                    Instant.ofEpochSecond(it).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA))
                }
                Text(
                    if (date != null) "$date 完成 · ${formatMoney(goal.amount, 0)}" else "已完成 · ${formatMoney(goal.amount, 0)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.Rounded.Check, contentDescription = "已完成", tint = palette.success, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalSheet(
    vm: AppViewModel,
    existing: GoalItem?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var amount by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.let { String.format(Locale.US, "%.2f", it.amount) }.orEmpty())
    }
    var icon by rememberSaveable(existing?.id) { mutableStateOf(existing?.icon?.ifBlank { GOAL_ICONS.first() } ?: GOAL_ICONS.first()) }
    var priority by rememberSaveable(existing?.id) { mutableStateOf((existing?.priority ?: 1).toString()) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    QuitBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            SheetHeading(
                title = if (existing != null) "编辑心愿" else "给未来，一个小小的期待",
                subtitle = "愿望不必宏大。只要它让你愿意再坚持一天，就值得被写下来。",
            )
            QuitTextField(
                value = title,
                onValueChange = { if (it.length <= 40) title = it },
                label = "心愿是什么",
                placeholder = "例如：一双舒服的跑鞋",
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuitTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { ch -> ch.isDigit() || ch == '.' }.take(11) },
                    label = "目标金额",
                    keyboardType = KeyboardType.Decimal,
                    suffix = "元",
                    modifier = Modifier.weight(1.25f),
                )
                QuitTextField(
                    value = priority,
                    onValueChange = { priority = it.filter(Char::isDigit).take(3) },
                    label = "优先级",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(0.75f),
                )
            }
            Spacer(Modifier.height(5.dp))
            Text("优先级数字越小，越先分配预计节省。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(15.dp))
            Text("选一个让心情变好的图标", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GOAL_ICONS.forEach { item ->
                    val selected = item == icon
                    Surface(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).clickable { icon = item },
                        shape = RoundedCornerShape(16.dp),
                        color = if (selected) palette.goldSoft else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) palette.gold else palette.outlineSoft),
                    ) {
                        Box(contentAlignment = Alignment.Center) { Text(item, fontSize = 23.sp) }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            QuitTextField(
                value = note,
                onValueChange = { if (it.length <= 160) note = it },
                label = "为什么想要它（可选）",
                placeholder = "比如：想重新跑起来，感受风。",
                singleLine = false,
                minLines = 2,
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = if (existing != null) "保存修改" else "保存心愿",
                onClick = {
                    val value = amount.toDoubleOrNull()
                    if (value == null) {
                        error = "请输入有效的目标金额"
                    } else {
                        val result = vm.saveGoal(
                            id = existing?.id ?: 0L,
                            title = title,
                            icon = icon,
                            amount = value,
                            priority = priority.toIntOrNull() ?: 1,
                            note = note.trim(),
                        )
                        if (result.isSuccess) {
                            Toast.makeText(context, "心愿已收好。", Toast.LENGTH_SHORT).show()
                            onSaved()
                        } else {
                            error = result.exceptionOrNull()?.message ?: "心愿未保存"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (existing != null) {
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.warning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("移除这个心愿", color = palette.warning)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (confirmDelete && existing != null) {
        QuitAlertDialog(
            title = "移除这个心愿？",
            text = "移除后，它在分配中的位置会被释放，已经完成的心愿不会受到影响。",
            confirmText = "移除",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                val result = vm.deleteGoal(existing.id)
                if (result.isSuccess) onSaved() else error = result.exceptionOrNull()?.message ?: "移除失败"
            },
            onDismiss = { confirmDelete = false },
        )
    }
}
