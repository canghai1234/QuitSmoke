package com.quitsmook.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.COPING_OPTIONS
import com.quitsmook.app.data.CravingDraft
import com.quitsmook.app.data.CravingItem
import com.quitsmook.app.data.TRIGGER_OPTIONS
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.MoodPicker
import com.quitsmook.app.ui.components.NumberScale
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.showDatePicker
import com.quitsmook.app.ui.util.showTimePicker
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CravingSheet(
    vm: AppViewModel,
    existing: CravingItem?,
    initialTs: Long,
    initialDuration: Int,
    initialOutcome: Int?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val zone = ZoneId.systemDefault()
    var outcome by rememberSaveable(existing?.id) {
        mutableIntStateOf(
            when (existing?.resisted ?: initialOutcome) {
                1 -> 0
                0 -> 1
                else -> 2
            },
        )
    }
    var intensity by rememberSaveable(existing?.id) { mutableStateOf(existing?.intensity) }
    var after by rememberSaveable(existing?.id) { mutableStateOf(existing?.intensityAfter) }
    var triggersCsv by rememberSaveable(existing?.id) { mutableStateOf(existing?.triggers?.joinToString("|").orEmpty()) }
    var copingCsv by rememberSaveable(existing?.id) { mutableStateOf(existing?.coping?.joinToString("|").orEmpty()) }
    var mood by rememberSaveable(existing?.id) { mutableStateOf(existing?.mood) }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note.orEmpty()) }
    var count by rememberSaveable(existing?.id) { mutableStateOf((existing?.count ?: 1).toString()) }
    var occurredAt by rememberSaveable(existing?.id) { mutableLongStateOf(existing?.ts ?: initialTs) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val triggers = triggersCsv.split('|').filter { it.isNotBlank() }.toSet()
    val coping = copingCsv.split('|').filter { it.isNotBlank() }.toSet()
    val zoned = remember(occurredAt) { Instant.ofEpochSecond(occurredAt).atZone(zone) }
    val dateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
    val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)

    fun toggleTag(current: String, tag: String): String {
        val list = current.split('|').filter { it.isNotBlank() }.toMutableList()
        if (!list.remove(tag)) list.add(tag)
        return list.joinToString("|")
    }

    QuitBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 700.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            SheetHeading(
                title = if (existing != null) "编辑这次烟瘾记录" else "记下这次烟瘾",
                subtitle = "不是交作业。只是更诚实地看见：什么触发了它，什么真正帮到了你。",
            )

            Text("这次的结果", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutcomeOption(
                    modifier = Modifier.weight(1f),
                    selected = outcome == 0,
                    icon = Icons.Rounded.CheckCircle,
                    label = "扛过去了",
                    selectedColor = palette.sage,
                    selectedContent = palette.onSage,
                    onClick = { outcome = 0 },
                )
                OutcomeOption(
                    modifier = Modifier.weight(1f),
                    selected = outcome == 1,
                    icon = Icons.Rounded.EditNote,
                    label = "吸了烟",
                    selectedColor = palette.accentContainer,
                    selectedContent = palette.onAccentContainer,
                    onClick = { outcome = 1 },
                )
                OutcomeOption(
                    modifier = Modifier.weight(0.86f),
                    selected = outcome == 2,
                    icon = Icons.Rounded.MoreHoriz,
                    label = "待补充",
                    selectedColor = palette.surfaceHigh,
                    selectedContent = MaterialTheme.colorScheme.primary,
                    onClick = { outcome = 2 },
                )
            }
            if (outcome == 1) {
                Spacer(Modifier.height(12.dp))
                QuitTextField(
                    value = count,
                    onValueChange = { count = it.filter(Char::isDigit).take(3) },
                    label = "实际吸了几支",
                    keyboardType = KeyboardType.Number,
                    suffix = "支",
                )
            }

            Spacer(Modifier.height(16.dp))
            Text("烟瘾强度（可选）", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            NumberScale(selected = intensity, onSelect = { intensity = it }, lowLabel = "轻微", highLabel = "非常强烈")
            Spacer(Modifier.height(12.dp))
            Text("应对后的强度（可选）", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            NumberScale(selected = after, onSelect = { after = it }, lowLabel = "几乎没有", highLabel = "仍然强烈")

            Spacer(Modifier.height(18.dp))
            Text("当时发生了什么？", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (tag in TRIGGER_OPTIONS) {
                    PillTag(tag, triggers.contains(tag), { triggersCsv = toggleTag(triggersCsv, tag) })
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("试过哪些方法？", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (tag in COPING_OPTIONS) {
                    PillTag(tag, coping.contains(tag), { copingCsv = toggleTag(copingCsv, tag) })
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("记录时的心情", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            MoodPicker(selected = mood, onSelect = { mood = it })

            Spacer(Modifier.height(16.dp))
            Text("发生时间", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    modifier = Modifier.weight(1.2f).clip(RoundedCornerShape(16.dp)).clickable {
                        showDatePicker(context, zoned.toLocalDate()) { picked ->
                            occurredAt = picked.atTime(zoned.toLocalTime()).atZone(zone).toEpochSecond()
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, palette.outlineSoft),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(zoned.format(dateFmt), style = MaterialTheme.typography.labelLarge)
                    }
                }
                Surface(
                    modifier = Modifier.weight(0.8f).clip(RoundedCornerShape(16.dp)).clickable {
                        showTimePicker(context, zoned.toLocalTime()) { picked ->
                            occurredAt = zoned.toLocalDate().atTime(picked).atZone(zone).toEpochSecond()
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, palette.outlineSoft),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text(zoned.format(timeFmt), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            QuitTextField(
                value = note,
                onValueChange = { if (it.length <= 240) note = it },
                label = "补充一点感受（可选）",
                placeholder = "比如：饭后特别想抽，喝完水好了一些。",
                singleLine = false,
                minLines = 2,
            )

            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                    Text(
                        error.orEmpty(),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                text = if (existing != null) "保存修改" else "保存这次记录",
                onClick = {
                    val resultValue = when (outcome) {
                        0 -> 1
                        1 -> 0
                        else -> null
                    }
                    val draft = CravingDraft(
                        id = existing?.id ?: 0L,
                        ts = occurredAt,
                        intensity = intensity,
                        intensityAfter = after,
                        triggers = triggers.toList(),
                        coping = coping.toList(),
                        resisted = resultValue,
                        durationSec = if (existing != null) existing.durationSec else initialDuration.coerceIn(0, 86400),
                        mood = mood,
                        source = existing?.source?.ifBlank { "rescue" } ?: "rescue",
                        note = note.trim(),
                        count = count.toIntOrNull() ?: 1,
                        breathingSince = 0,
                    )
                    val result = vm.saveCraving(draft)
                    if (result.isSuccess) {
                        val saved = when (resultValue) {
                            1 -> "记下了。这一次，你选择了不抽。"
                            0 -> "谢谢你如实记下。一次反复，不会抹去之前的努力。"
                            else -> "已记下，之后可以随时补充结果。"
                        }
                        Toast.makeText(context, saved, Toast.LENGTH_SHORT).show()
                        onSaved()
                    } else {
                        error = result.exceptionOrNull()?.message ?: "记录未保存，请检查输入"
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (existing != null) {
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.warning)
                    Spacer(Modifier.width(6.dp))
                    Text("删除这条记录", color = palette.warning)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (confirmDelete && existing != null) {
        QuitAlertDialog(
            title = "删除这条烟瘾记录？",
            text = "如果它关联了一次吸烟记录，当天打卡中的支数也会同步修正。删除后无法恢复。",
            confirmText = "删除",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                val result = vm.deleteCraving(existing.id)
                if (result.isSuccess) onSaved() else error = result.exceptionOrNull()?.message ?: "删除失败"
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun OutcomeOption(
    modifier: Modifier,
    selected: Boolean,
    icon: ImageVector,
    label: String,
    selectedColor: Color,
    selectedContent: Color,
    onClick: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    Surface(
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) selectedColor else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) selectedContent else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, if (selected) selectedContent.copy(alpha = 0.35f) else palette.outlineSoft),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 11.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}
