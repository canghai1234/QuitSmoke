package com.quitsmook.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FamilyRestroom
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.WbSunny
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.REASON_OPTIONS
import com.quitsmook.app.system.ReminderScheduler
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.InfoBanner
import com.quitsmook.app.ui.components.LeafMark
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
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
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun OnboardingScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalQuitPalette.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var mode by rememberSaveable { mutableIntStateOf(1) }
    var startAt by rememberSaveable { mutableLongStateOf(vm.now) }
    var daily by rememberSaveable { mutableStateOf(vm.snapshot.dailyCigarettes.toString()) }
    var price by rememberSaveable { mutableStateOf(String.format(Locale.US, "%.2f", vm.snapshot.pricePerPack)) }
    var perPack by rememberSaveable { mutableStateOf(vm.snapshot.cigarettesPerPack.toString()) }
    var years by rememberSaveable { mutableStateOf(vm.snapshot.pref("smokingYears")) }
    var reasonsCsv by rememberSaveable { mutableStateOf(vm.snapshot.pref("quitReasons")) }
    var motivation by rememberSaveable { mutableStateOf(vm.snapshot.personalMotivation) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                error = null
                val result = withContext(Dispatchers.IO) {
                    readTextFromUri(context, uri).mapCatching { raw -> vm.repository.importBackup(raw).getOrThrow() }
                }
                if (result.isSuccess) {
                    vm.refresh(showBadgeToast = false)
                    runCatching { ReminderScheduler.schedule(context) }
                    runCatching { WidgetUpdater.updateAll(context, vm.snapshot) }
                }
                busy = false
                if (result.isFailure) error = result.exceptionOrNull()?.message ?: "无法恢复这个备份"
            }
        }
    }

    fun profileError(): String? {
        val d = daily.toIntOrNull()
        val p = price.toDoubleOrNull()
        val n = perPack.toIntOrNull()
        if (d == null || d !in 1..500) return "每天吸烟支数应为 1 至 500 的整数"
        if (n == null || n !in 1..500) return "每包支数应为 1 至 500 的整数"
        if (p == null || !p.isFinite() || p < 0 || p > 1_000_000) return "请输入有效的每包价格"
        if (years.isNotBlank() && (years.toIntOrNull() == null || years.toInt() !in 0..120)) {
            return "吸烟年限可留空，或填写 0 至 120 的整数"
        }
        return null
    }

    fun continueFlow() {
        error = null
        when (step) {
            0 -> step = 1
            1 -> step = 2
            2 -> {
                val problem = profileError()
                if (problem != null) error = problem else step = 3
            }
            else -> {
                val problem = profileError()
                if (problem != null) {
                    error = problem
                    step = 2
                } else {
                    val start = if (mode == 1) vm.repository.nowSec() else startAt
                    val data = mapOf(
                        "quitDateTime" to start,
                        "dailyCigarettes" to daily.toInt(),
                        "pricePerPack" to price.toDouble(),
                        "cigarettesPerPack" to perPack.toInt(),
                        "smokingYears" to years.trim(),
                        "personalMotivation" to motivation.trim(),
                        "quitReasons" to reasonsCsv.split(',').filter { it.isNotBlank() }.joinToString(","),
                    )
                    vm.completeOnboarding(data).onFailure { error = it.message ?: "创建计划失败" }
                }
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Brand bar
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LeafMark(Modifier.size(30.dp))
                Spacer(Modifier.width(8.dp))
                Text("QuitSmoke", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(9.dp))
                Text(
                    "QUIT SMOOK",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 1.4.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${step + 1} / 4",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (index in 0..3) {
                    Box(
                        modifier = Modifier
                            .weight(if (index == step) 2.2f else 1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (index <= step) palette.accent else palette.track,
                            ),
                    )
                }
            }

            Crossfade(
                targetState = step,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                animationSpec = tween(240),
                label = "onboardingStep",
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 22.dp)
                        .padding(top = 20.dp, bottom = 16.dp),
                ) {
                    when (currentStep) {
                        0 -> WelcomeStep()
                        1 -> StartStep(
                            mode = mode,
                            startAt = startAt,
                            onMode = { choice ->
                                mode = choice
                                val now = ZonedDateTime.now()
                                startAt = when (choice) {
                                    0 -> now.minusDays(1).withHour(20).withMinute(0).withSecond(0).withNano(0).toEpochSecond()
                                    1 -> now.toEpochSecond()
                                    else -> now.plusDays(1).withHour(8).withMinute(0).withSecond(0).withNano(0).toEpochSecond()
                                }
                            },
                            onDateClick = {
                                val current = Instant.ofEpochSecond(startAt).atZone(ZoneId.systemDefault())
                                showDatePicker(context, current.toLocalDate()) { picked ->
                                    startAt = picked.atTime(current.toLocalTime()).atZone(ZoneId.systemDefault()).toEpochSecond()
                                }
                            },
                            onTimeClick = {
                                val current = Instant.ofEpochSecond(startAt).atZone(ZoneId.systemDefault())
                                showTimePicker(context, current.toLocalTime()) { picked ->
                                    startAt = current.toLocalDate().atTime(picked).atZone(ZoneId.systemDefault()).toEpochSecond()
                                }
                            },
                        )
                        2 -> HabitStep(
                            daily = daily,
                            price = price,
                            perPack = perPack,
                            years = years,
                            onDaily = { daily = it.filter(Char::isDigit).take(3) },
                            onPrice = { price = it.filter { ch -> ch.isDigit() || ch == '.' }.take(9) },
                            onPerPack = { perPack = it.filter(Char::isDigit).take(3) },
                            onYears = { years = it.filter(Char::isDigit).take(3) },
                        )
                        else -> ReasonStep(
                            selectedCsv = reasonsCsv,
                            onToggle = { reason ->
                                val list = reasonsCsv.split(',').filter { it.isNotBlank() }.toMutableList()
                                if (list.contains(reason)) list.remove(reason) else list.add(reason)
                                reasonsCsv = list.joinToString(",")
                            },
                            motivation = motivation,
                            onMotivation = { if (it.length <= 120) motivation = it },
                            onRestore = { restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                        )
                    }

                    if (error != null) {
                        Spacer(Modifier.height(14.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                error.orEmpty(),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                    if (busy) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "正在读取并校验备份…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step > 0) {
                    SoftButton(
                        text = "上一步",
                        onClick = { error = null; step -= 1 },
                        modifier = Modifier.width(98.dp),
                        height = 56.dp,
                    )
                }
                PrimaryButton(
                    text = when (step) {
                        0 -> "开始我的无烟计划"
                        3 -> "开启无烟生活"
                        else -> "继续"
                    },
                    onClick = ::continueFlow,
                    modifier = Modifier.weight(1f),
                    icon = if (step == 0 || step == 3) null else Icons.Rounded.ArrowForward,
                    enabled = !busy,
                    height = 56.dp,
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    val palette = LocalQuitPalette.current
    Spacer(Modifier.height(8.dp))
    Box(
        modifier = Modifier.fillMaxWidth().height(226.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(212.dp)
                .clip(CircleShape)
                .background(palette.sage),
        )
        Box(
            modifier = Modifier
                .size(168.dp)
                .clip(CircleShape)
                .background(palette.accentContainer.copy(alpha = 0.55f)),
        )
        LeafMark(modifier = Modifier.size(132.dp), tint = palette.onSage, accent = palette.accent)
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 24.dp, end = 42.dp)
                .size(13.dp)
                .clip(CircleShape)
                .background(palette.accent),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 40.dp, bottom = 26.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(palette.gold),
        )
    }
    Spacer(Modifier.height(10.dp))
    Text(
        "A QUIETER WAY FORWARD",
        style = MaterialTheme.typography.labelSmall,
        color = palette.accent,
        letterSpacing = 1.6.sp,
    )
    Spacer(Modifier.height(10.dp))
    Text(
        "把自由，\n留在每一次\n呼吸里。",
        style = MaterialTheme.typography.displayMedium,
        color = MaterialTheme.colorScheme.onBackground,
    )
    Spacer(Modifier.height(14.dp))
    Text(
        "不必和烟瘾硬碰硬。先理解它，再陪自己慢慢走出来。每一次记录，都是在为想要的生活投票。",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(22.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MiniAssurance(Icons.Rounded.Lock, "只存本机")
        MiniAssurance(Icons.Rounded.CheckCircle, "无广告")
        MiniAssurance(Icons.Rounded.Favorite, "不评判")
    }
}

@Composable
private fun MiniAssurance(icon: ImageVector, text: String) {
    val palette = LocalQuitPalette.current
    Surface(shape = RoundedCornerShape(50), color = palette.sage, contentColor = palette.onSage) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp))
            Text(text, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun StartStep(
    mode: Int,
    startAt: Long,
    onMode: (Int) -> Unit,
    onDateClick: () -> Unit,
    onTimeClick: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    Text("你的起点", style = MaterialTheme.typography.labelSmall, color = palette.accent, letterSpacing = 1.4.sp)
    Spacer(Modifier.height(8.dp))
    Text("从哪一刻开始，\n由你决定。", style = MaterialTheme.typography.headlineLarge)
    Spacer(Modifier.height(8.dp))
    Text(
        "过去、现在，或是为一个更从容的未来做准备，都没有关系。",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(20.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StartOptionCard(
            selected = mode == 0,
            icon = Icons.Rounded.History,
            title = "我已经开始了",
            subtitle = "选一个过去的日期，把已经走过的路记下来",
            onClick = { onMode(0) },
        )
        StartOptionCard(
            selected = mode == 1,
            icon = Icons.Rounded.WbSunny,
            title = "就从现在开始",
            subtitle = "从此刻起，认真对待每一次想抽烟的冲动",
            onClick = { onMode(1) },
        )
        StartOptionCard(
            selected = mode == 2,
            icon = Icons.Rounded.Event,
            title = "先为未来做准备",
            subtitle = "设定一个计划起点，在那之前先熟悉应对方法",
            onClick = { onMode(2) },
        )
    }
    Spacer(Modifier.height(20.dp))
    if (mode == 1) {
        InfoBanner(
            icon = Icons.Rounded.AccessTime,
            text = "计时会从你完成引导的那一刻开始。先慢慢选，不着急。",
            background = palette.sage,
        )
    } else {
        val zoned = Instant.ofEpochSecond(startAt).atZone(ZoneId.systemDefault())
        val dateFmt = DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA)
        val timeFmt = DateTimeFormatter.ofPattern("HH:mm", Locale.US)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(
                modifier = Modifier.weight(1.45f).clip(RoundedCornerShape(18.dp)).clickable(onClick = onDateClick),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, palette.outlineSoft),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = palette.accent, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text("日期", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(zoned.format(dateFmt), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            Surface(
                modifier = Modifier.weight(0.8f).clip(RoundedCornerShape(18.dp)).clickable(onClick = onTimeClick),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, palette.outlineSoft),
            ) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AccessTime, contentDescription = null, tint = palette.accent, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(9.dp))
                    Column {
                        Text("时间", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(zoned.format(timeFmt), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            if (mode == 0) "如果这是过去的起点，应用会按这个时间估算已节省的金额和少吸的支数。"
            else "准备期里，你可以先练习呼吸、写下戒烟理由，等起点到来后再开始计时。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StartOptionCard(
    selected: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = if (selected) palette.sage else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else palette.outlineSoft),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 15.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(42.dp).clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else palette.track),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (selected) palette.onSage else MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(
                modifier = Modifier.size(22.dp).clip(CircleShape)
                    .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                    .then(if (selected) Modifier else Modifier.background(Color.Transparent)),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(15.dp))
                else Box(Modifier.size(20.dp).clip(CircleShape).background(palette.track))
            }
        }
    }
}

@Composable
private fun HabitStep(
    daily: String,
    price: String,
    perPack: String,
    years: String,
    onDaily: (String) -> Unit,
    onPrice: (String) -> Unit,
    onPerPack: (String) -> Unit,
    onYears: (String) -> Unit,
) {
    val palette = LocalQuitPalette.current
    Text("你的习惯", style = MaterialTheme.typography.labelSmall, color = palette.accent, letterSpacing = 1.4.sp)
    Spacer(Modifier.height(8.dp))
    Text("先了解过去的节奏，\n不批评，只记录。", style = MaterialTheme.typography.headlineLarge)
    Spacer(Modifier.height(8.dp))
    Text(
        "这些数字只用来估算少吸的支数与省下的钱，之后可以随时调整。",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(20.dp))
    // Live estimate card
    val d = daily.toIntOrNull()
    val p = price.toDoubleOrNull()
    val n = perPack.toIntOrNull()
    val dailyCost = if (d != null && p != null && n != null && d in 1..500 && n in 1..500 && p >= 0) d * p / n else null
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = palette.sage,
        contentColor = palette.onSage,
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text("按你的习惯估算", style = MaterialTheme.typography.labelMedium, color = palette.onSage.copy(alpha = 0.75f))
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("每天约 ", style = MaterialTheme.typography.bodyMedium, color = palette.onSage.copy(alpha = 0.8f))
                Text(
                    if (dailyCost != null) "¥${"%.2f".format(dailyCost)}" else "—",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.onSage,
                )
                Spacer(Modifier.width(6.dp))
                Text("用于吸烟", style = MaterialTheme.typography.bodySmall, color = palette.onSage.copy(alpha = 0.75f))
            }
            if (d != null && n != null && n > 0 && p != null) {
                Spacer(Modifier.height(3.dp))
                Text("约 ${"%.2f".format(p / n)} 元 / 支 · 每月约 ¥${"%.0f".format(dailyCost!! * 30)}", style = MaterialTheme.typography.bodySmall, color = palette.onSage.copy(alpha = 0.75f))
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuitTextField(
            value = daily,
            onValueChange = onDaily,
            label = "每天吸几支",
            keyboardType = KeyboardType.Number,
            suffix = "支",
            modifier = Modifier.weight(1f),
        )
        QuitTextField(
            value = perPack,
            onValueChange = onPerPack,
            label = "每包几支",
            keyboardType = KeyboardType.Number,
            suffix = "支",
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuitTextField(
            value = price,
            onValueChange = onPrice,
            label = "每包价格",
            keyboardType = KeyboardType.Decimal,
            suffix = "元",
            modifier = Modifier.weight(1f),
        )
        QuitTextField(
            value = years,
            onValueChange = onYears,
            label = "吸烟年限（可选）",
            keyboardType = KeyboardType.Number,
            suffix = "年",
            modifier = Modifier.weight(1f),
        )
    }
    Spacer(Modifier.height(14.dp))
    Text(
        "不必填写得非常精确。重点不是过去吸了多少，而是从今天起，每一支少吸的烟都算数。",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

val onboardingReasonIcons = listOf(
    Icons.Rounded.HealthAndSafety,
    Icons.Rounded.FamilyRestroom,
    Icons.Rounded.Favorite,
    Icons.Rounded.Savings,
    Icons.Rounded.SelfImprovement,
    Icons.Rounded.DirectionsRun,
    Icons.Rounded.CheckCircle,
)

@Composable
private fun ReasonStep(
    selectedCsv: String,
    onToggle: (String) -> Unit,
    motivation: String,
    onMotivation: (String) -> Unit,
    onRestore: () -> Unit,
) {
    val palette = LocalQuitPalette.current
    val selected = selectedCsv.split(',').filter { it.isNotBlank() }.toSet()
    Text("你的理由", style = MaterialTheme.typography.labelSmall, color = palette.accent, letterSpacing = 1.4.sp)
    Spacer(Modifier.height(8.dp))
    Text("什么东西，\n比这一支烟更重要？", style = MaterialTheme.typography.headlineLarge)
    Spacer(Modifier.height(8.dp))
    Text(
        "烟瘾来袭时，我们会把这句话递给你。也可以先跳过，之后在设置里补上。",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(18.dp))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in REASON_OPTIONS.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { reason ->
                    val index = REASON_OPTIONS.indexOf(reason)
                    val isSelected = selected.contains(reason)
                    Surface(
                        modifier = Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { onToggle(reason) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) palette.sage else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else palette.outlineSoft),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                onboardingReasonIcons.getOrElse(index) { Icons.Rounded.CheckCircle },
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(reason, style = MaterialTheme.typography.labelLarge, color = if (isSelected) palette.onSage else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    QuitTextField(
        value = motivation,
        onValueChange = onMotivation,
        label = "写一句话，留给想抽烟时的自己",
        placeholder = "例如：我想陪孩子跑完第一个五公里。",
        singleLine = false,
        minLines = 3,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        "${motivation.length} / 120",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.End,
    )
    Spacer(Modifier.height(16.dp))
    TextButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(7.dp))
        Text("已经有旧版备份？从本地 JSON 恢复", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
