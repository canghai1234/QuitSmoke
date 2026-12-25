package com.quitsmook.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.HealthRecord
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PageHeading
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SectionHeading
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatShort
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HealthJournalScreen(vm: AppViewModel, onBack: () -> Unit) {
    val palette = LocalQuitPalette.current
    val context = LocalContext.current
    val today = remember(vm.now / 60_000L) {
        Instant.ofEpochSecond(vm.now).atZone(ZoneId.systemDefault()).toLocalDate()
    }
    val records = remember(vm.dataRevision) { vm.repository.getHealthRecords(60) }
    val recordMap = remember(records) { records.associateBy { it.date } }
    var selectedDate by rememberSaveable { mutableStateOf(today.toString()) }
    val selected = recordMap[selectedDate]
    val recentDays = remember(today) { (0..6).map { today.minusDays(it.toLong()) } }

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
            title = "身体感受",
            subtitle = "记录变化，不是为了打分，而是为了更懂自己。",
            onBack = onBack,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            recentDays.forEachIndexed { index, day ->
                val selectedDay = day.toString() == selectedDate
                val hasRecord = recordMap.containsKey(day.toString())
                Surface(
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { selectedDate = day.toString() },
                    shape = RoundedCornerShape(16.dp),
                    color = if (selectedDay) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    contentColor = if (selectedDay) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, if (selectedDay) MaterialTheme.colorScheme.primary else palette.outlineSoft),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            when (index) {
                                0 -> "今天"
                                1 -> "昨天"
                                else -> "周${listOf("一", "二", "三", "四", "五", "六", "日")[day.dayOfWeek.value - 1]}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(day.formatShort(), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier.size(5.dp).clip(androidx.compose.foundation.shape.CircleShape).background(
                                when {
                                    selectedDay && hasRecord -> MaterialTheme.colorScheme.onPrimary
                                    selectedDay -> MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f)
                                    hasRecord -> palette.success
                                    else -> palette.track
                                },
                            ),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "1 表示很不舒服，5 表示很舒适。未选择的项目会保持空白，你不必每一项都回答。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(15.dp))

        key(selectedDate, selected?.updatedAt ?: 0L) {
            HealthForm(
                selectedDate = selectedDate,
                initial = selected,
                isToday = selectedDate == today.toString(),
                onSave = { breathing, sleep, energy, exercise, cough, taste, note ->
                    vm.saveHealthRecord(selectedDate, breathing, sleep, energy, exercise, cough, taste, note).also { result ->
                        Toast.makeText(
                            context,
                            result.exceptionOrNull()?.message ?: "今天的身体感受，已记下。",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )
        }

        if (records.isNotEmpty()) {
            Spacer(Modifier.height(25.dp))
            SectionHeading(
                eyebrow = "YOUR BODY'S NOTES",
                title = "最近的身体感受",
                subtitle = "回看时，也许会发现一些悄悄变好的地方。",
            )
            Spacer(Modifier.height(11.dp))
            records.take(12).forEachIndexed { index, record ->
                if (index > 0) Spacer(Modifier.height(9.dp))
                HealthRecordCard(record, onClick = {
                    selectedDate = record.date
                })
            }
        }
    }
}

@Composable
private fun HealthForm(
    selectedDate: String,
    initial: HealthRecord?,
    isToday: Boolean,
    onSave: (Int?, Int?, Int?, Int?, Int?, Int?, String) -> Result<Unit>,
) {
    val palette = LocalQuitPalette.current
    var breathing by rememberSaveable { mutableStateOf(initial?.breathing) }
    var sleep by rememberSaveable { mutableStateOf(initial?.sleep) }
    var energy by rememberSaveable { mutableStateOf(initial?.energy) }
    var exercise by rememberSaveable { mutableStateOf(initial?.exercise) }
    var cough by rememberSaveable { mutableStateOf(initial?.cough) }
    var taste by rememberSaveable { mutableStateOf(initial?.taste) }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val date = runCatching { LocalDate.parse(selectedDate) }.getOrNull()

    QuitCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
        Text(
            (date?.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)) ?: selectedDate) +
                if (isToday) " · 今天" else "",
            style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(12.dp))
        HealthRatingRow("呼吸", "呼吸是否顺畅、轻松", breathing) { breathing = it }
        Spacer(Modifier.height(11.dp))
        HealthRatingRow("睡眠", "昨晚睡得是否安稳", sleep) { sleep = it }
        Spacer(Modifier.height(11.dp))
        HealthRatingRow("精神", "白天的精力和专注", energy) { energy = it }
        Spacer(Modifier.height(11.dp))
        HealthRatingRow("运动", "活动时的体力和耐力", exercise) { exercise = it }
        Spacer(Modifier.height(11.dp))
        HealthRatingRow("咳嗽", "咳嗽、气短或胸口不适", cough) { cough = it }
        Spacer(Modifier.height(11.dp))
        HealthRatingRow("味觉 / 嗅觉", "食物和空气的气味", taste) { taste = it }
        Spacer(Modifier.height(16.dp))
        QuitTextField(
            value = note,
            onValueChange = { if (it.length <= 240) note = it },
            label = "其他感受（可选）",
            placeholder = "比如：今天爬楼梯没那么喘了。",
            singleLine = false,
            minLines = 2,
        )
        if (error != null) {
            Spacer(Modifier.height(10.dp))
            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(14.dp)) {
                Text(
                    error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                )
            }
        }
        Spacer(Modifier.height(15.dp))
        PrimaryButton(
            text = if (initial != null) "保存修改" else "保存今天的感受",
            onClick = {
                val result = onSave(breathing, sleep, energy, exercise, cough, taste, note.trim())
                if (result.isFailure) error = result.exceptionOrNull()?.message ?: "未保存，请稍后再试"
                else error = null
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(5.dp))
        Text(
            "所有评分都可以留空。只记录你此刻真正感受到的。",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun HealthRatingRow(
    title: String,
    hint: String,
    value: Int?,
    onChange: (Int?) -> Unit,
) {
    val palette = LocalQuitPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(1.dp))
            Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            for (number in 1..5) {
                val selected = value == number
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                        .then(
                            if (selected) Modifier else Modifier.background(MaterialTheme.colorScheme.surface),
                        )
                        .clip(RoundedCornerShape(11.dp))
                        .clickable { onChange(if (selected) null else number) },
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else palette.outlineSoft),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                number.toString(),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HealthRecordCard(record: HealthRecord, onClick: () -> Unit) {
    val date = runCatching { LocalDate.parse(record.date) }.getOrNull()
    val items = listOfNotNull(
        record.breathing?.let { "呼吸 $it" },
        record.sleep?.let { "睡眠 $it" },
        record.energy?.let { "精神 $it" },
        record.exercise?.let { "运动 $it" },
        record.cough?.let { "咳嗽 $it" },
        record.taste?.let { "味觉 $it" },
    )
    QuitCard(
        onClick = onClick,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                date?.format(DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA)) ?: record.date,
                style = MaterialTheme.typography.labelMedium,
                color = LocalQuitPalette.current.accent,
            )
            Spacer(Modifier.weight(1f))
            Text("共 ${items.size} 项", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (items.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                items.forEach { item ->
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(
                            item,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (record.note.isNotBlank()) {
            Spacer(Modifier.height(9.dp))
            Text("“${record.note}”", style = MaterialTheme.typography.bodyMedium)
        }
        if (items.isEmpty() && record.note.isBlank()) {
            Spacer(Modifier.height(7.dp))
            Text("这一天空着，也没有关系。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
