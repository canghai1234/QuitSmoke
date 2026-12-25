package com.quitsmook.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.quitsmook.app.data.Checkin
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.MoodPicker
import com.quitsmook.app.ui.components.NumberScale
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.theme.LocalQuitPalette
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun CheckinSheet(
    vm: AppViewModel,
    date: String,
    existing: Checkin?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    var smoked by rememberSaveable(date) { mutableStateOf(existing?.smoked ?: false) }
    var count by rememberSaveable(date) { mutableStateOf(if ((existing?.count ?: 0) > 0) existing?.count.toString() else "") }
    var mood by rememberSaveable(date) { mutableStateOf(existing?.mood) }
    var cravingLevel by rememberSaveable(date) { mutableStateOf(existing?.cravingLevel) }
    var note by rememberSaveable(date) { mutableStateOf(existing?.note.orEmpty()) }
    var error by rememberSaveable(date) { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val prettyDate = runCatching {
        LocalDate.parse(date).format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA))
    }.getOrDefault(date)

    QuitBottomSheet(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 700.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            SheetHeading(
                title = if (existing != null) "编辑 $prettyDate 的记录" else "记录 $prettyDate",
                subtitle = "如实记下今天，不需要完美。你的感受比数字更重要。",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                CheckinChoice(
                    modifier = Modifier.weight(1f),
                    selected = !smoked,
                    icon = Icons.Rounded.CheckCircle,
                    title = "今天无烟",
                    background = palette.sage,
                    foreground = palette.onSage,
                    onClick = { smoked = false },
                )
                CheckinChoice(
                    modifier = Modifier.weight(1f),
                    selected = smoked,
                    icon = Icons.Rounded.EditNote,
                    title = "有吸烟",
                    background = palette.accentContainer,
                    foreground = palette.onAccentContainer,
                    onClick = { smoked = true },
                )
            }
            if (smoked) {
                Spacer(Modifier.height(12.dp))
                QuitTextField(
                    value = count,
                    onValueChange = { count = it.filter(Char::isDigit).take(3) },
                    label = "当天一共吸了几支",
                    placeholder = "包含通过烟瘾记录填写的支数",
                    keyboardType = KeyboardType.Number,
                    suffix = "支",
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    "这里填写当天的总支数。如果已经单独记过烟瘾，应用只会补上差额。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(18.dp))
            Text("今天的心情", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            MoodPicker(selected = mood, onSelect = { mood = it })
            Spacer(Modifier.height(18.dp))
            Text("今天最强的烟瘾", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            NumberScale(
                selected = cravingLevel,
                onSelect = { cravingLevel = it },
                lowLabel = "没有想抽",
                highLabel = "非常强烈",
            )
            Spacer(Modifier.height(16.dp))
            QuitTextField(
                value = note,
                onValueChange = { if (it.length <= 300) note = it },
                label = "想留给自己的一句话（可选）",
                placeholder = "今天有什么值得记住的小事？",
                singleLine = false,
                minLines = 3,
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
                text = if (existing != null) "保存修改" else "保存这一天",
                onClick = {
                    val result = vm.saveCheckin(
                        date = date,
                        smoked = smoked,
                        count = if (smoked) count.toIntOrNull() ?: 0 else 0,
                        mood = mood,
                        cravingLevel = cravingLevel,
                        note = note.trim(),
                    )
                    if (result.isSuccess) {
                        Toast.makeText(context, "这一天，已记下。", Toast.LENGTH_SHORT).show()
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
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = palette.warning, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("删除这一天的打卡", color = palette.warning)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (confirmDelete) {
        QuitAlertDialog(
            title = "删除 $prettyDate 的打卡？",
            text = "这会删除打卡中的心情、烟瘾强度和日记，并移除打卡时补录的支数；单独记录的烟瘾与呼吸练习会保留。",
            confirmText = "删除打卡",
            destructive = true,
            onConfirm = {
                confirmDelete = false
                val result = vm.deleteCheckin(date)
                if (result.isSuccess) {
                    Toast.makeText(context, "打卡已删除", Toast.LENGTH_SHORT).show()
                    onSaved()
                } else {
                    error = result.exceptionOrNull()?.message ?: "删除失败"
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun CheckinChoice(
    modifier: Modifier,
    selected: Boolean,
    icon: ImageVector,
    title: String,
    background: Color,
    foreground: Color,
    onClick: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    Surface(
        modifier = modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) background else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) foreground else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, if (selected) foreground.copy(alpha = 0.35f) else palette.outlineSoft),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(21.dp))
            Text(title, style = MaterialTheme.typography.labelLarge)
        }
    }
}
