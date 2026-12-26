package com.quitsmook.app.ui.v3

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.quitsmook.app.data.CravingAnalytics
import com.quitsmook.app.data.dailyStepFor
import com.quitsmook.app.data.growthStageFor
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.ProgressLine
import com.quitsmook.app.ui.components.QuitAlertDialog
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatMoney
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

private data class DisplaySettings(
    val theme: String = "brand",
    val growth: Boolean = true,
    val health: Boolean = true,
    val wish: Boolean = true,
    val money: Boolean = false,
    val totalDays: Boolean = false,
    val urge: Boolean = false,
    val smallStep: Boolean = false,
    val personalReason: Boolean = false,
    val showWishName: Boolean = false,
    val antiMistouch: Boolean = true,
    val keepAwake: Boolean = false,
    val showDate: Boolean = true,
    val brandFooter: Boolean = true,
)

private fun parseDisplaySettings(raw: String): DisplaySettings {
    val o = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrElse { JSONObject() }
    val d = DisplaySettings()
    return DisplaySettings(
        theme = o.optString("theme", d.theme).takeIf { it in listOf("brand", "day", "night") } ?: d.theme,
        growth = o.optBoolean("growth", d.growth),
        health = o.optBoolean("health", d.health),
        wish = o.optBoolean("wish", d.wish),
        money = o.optBoolean("money", d.money),
        totalDays = o.optBoolean("totalDays", d.totalDays),
        urge = o.optBoolean("urge", d.urge),
        smallStep = o.optBoolean("smallStep", d.smallStep),
        personalReason = o.optBoolean("personalReason", d.personalReason),
        showWishName = o.optBoolean("showWishName", d.showWishName),
        antiMistouch = o.optBoolean("antiMistouch", d.antiMistouch),
        keepAwake = o.optBoolean("keepAwake", d.keepAwake),
        showDate = o.optBoolean("showDate", d.showDate),
        brandFooter = o.optBoolean("brandFooter", d.brandFooter),
    )
}

private fun DisplaySettings.toJson(): String = JSONObject().apply {
    put("theme", theme); put("growth", growth); put("health", health); put("wish", wish)
    put("money", money); put("totalDays", totalDays); put("urge", urge); put("smallStep", smallStep)
    put("personalReason", personalReason); put("showWishName", showWishName)
    put("antiMistouch", antiMistouch); put("keepAwake", keepAwake); put("showDate", showDate); put("brandFooter", brandFooter)
}.toString()

@Composable
fun DisplayV3Screen(vm: AppViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val view = LocalView.current
    val saved = remember { parseDisplaySettings(vm.repository.v3Get("displayConfig", "")) }
    var theme by rememberSaveable { mutableStateOf(saved.theme) }
    var growth by rememberSaveable { mutableStateOf(saved.growth) }
    var health by rememberSaveable { mutableStateOf(saved.health) }
    var wish by rememberSaveable { mutableStateOf(saved.wish) }
    var money by rememberSaveable { mutableStateOf(saved.money) }
    var totalDays by rememberSaveable { mutableStateOf(saved.totalDays) }
    var urge by rememberSaveable { mutableStateOf(saved.urge) }
    var smallStep by rememberSaveable { mutableStateOf(saved.smallStep) }
    var personalReason by rememberSaveable { mutableStateOf(saved.personalReason) }
    var showWishName by rememberSaveable { mutableStateOf(saved.showWishName) }
    var antiMistouch by rememberSaveable { mutableStateOf(saved.antiMistouch) }
    var keepAwake by rememberSaveable { mutableStateOf(saved.keepAwake) }
    var showDate by rememberSaveable { mutableStateOf(saved.showDate) }
    var brandFooter by rememberSaveable { mutableStateOf(saved.brandFooter) }
    var presenting by rememberSaveable { mutableStateOf(false) }
    var controlsVisible by rememberSaveable { mutableStateOf(false) }
    var controlsEpoch by remember { mutableIntStateOf(0) }
    var confirmExit by remember { mutableStateOf(false) }
    val settings = DisplaySettings(theme, growth, health, wish, money, totalDays, urge, smallStep, personalReason, showWishName, antiMistouch, keepAwake, showDate, brandFooter)

    BackHandler(enabled = presenting) {
        controlsVisible = true
    }
    LaunchedEffect(presenting) {
        if (presenting) { controlsVisible = true; controlsEpoch += 1 }
    }
    LaunchedEffect(presenting, controlsVisible, controlsEpoch) {
        if (presenting && controlsVisible) {
            delay(3000)
            controlsVisible = false
        }
    }
    DisposableEffect(presenting) {
        val activity = view.context as? Activity
        val window = activity?.window
        val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
        if (presenting) {
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = keepAwake
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
            view.keepScreenOn = false
        }
        onDispose {
            view.keepScreenOn = false
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    if (!presenting) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
            V3TopBar(title = "展示模式", subtitle = "给自己、朋友或医生，一个安静的大屏。", onBack = onBack)
            V3Banner("默认只展示计时、成长与健康下一步。金额、个人理由、心愿名称需要你主动打开；日记永不展示。", tone = "sage")
            Text("主题", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("brand" to "松绿·品牌", "day" to "暖纸·日光", "night" to "墨夜·床头").forEach { (id, label) ->
                    PillTag(label, theme == id, { theme = id }, modifier = Modifier.weight(1f))
                }
            }
            Text("显示模块", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            QuitCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                DisplayCheck("无烟计时（必选）", true, {})
                DisplayCheck("成长阶段与成长树", growth) { growth = it }
                DisplayCheck("身体的下一步", health) { health = it }
                if (vm.snapshot.estimatesEnabled) DisplayCheck("当前心愿 · 只显示进度", wish) { wish = it }
                if (wish && vm.snapshot.estimatesEnabled) DisplayCheck("  显示心愿名称", showWishName) { showWishName = it }
                if (vm.snapshot.estimatesEnabled) DisplayCheck("预计节省 / 少吸支数", money) { money = it }
                DisplayCheck("累计无烟日", totalDays) { totalDays = it }
                DisplayCheck("烟瘾抵抗摘要", urge) { urge = it }
                DisplayCheck("今日一小步", smallStep) { smallStep = it }
                DisplayCheck("个人理由", personalReason) { personalReason = it }
            }
            QuitCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)) {
                DisplayCheck("防误触 · 长按 1.2 秒退出", antiMistouch) { antiMistouch = it }
                DisplayCheck("保持亮屏（仅展示期间）", keepAwake) { keepAwake = it }
                DisplayCheck("显示日期", showDate) { showDate = it }
                DisplayCheck("显示品牌脚注", brandFooter) { brandFooter = it }
            }
            Text("个人理由在展示模式中关闭；如你打开它，屏幕内容可能被旁边的人看见，系统截图也会包含。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (money && wish) { /* configurable amount; wish remains a progress bar with optional name */ }
            PrimaryButton("开始展示", {
                val r = vm.putExtra("displayConfig", settings.toJson())
                if (r.isFailure) {
                    android.widget.Toast.makeText(context, r.exceptionOrNull()?.message ?: "设置未保存", android.widget.Toast.LENGTH_SHORT).show()
                } else {
                    presenting = true
                }
            }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
        }
        return
    }

    val themeColors = when (theme) {
        "day" -> Triple(Color(0xFFF7F4EC), Color(0xFF183A31), Color(0xFFD86B43))
        "night" -> Triple(Color(0xFF0B1210), Color(0xFFF5EBDD), Color(0xFFE7C678))
        else -> Triple(Color(0xFF143D33), Color(0xFFFFF6EA), Color(0xFFF2A27A))
    }
    val bg = themeColors.first; val fg = themeColors.second; val accent = themeColors.third
    val muted = if (theme == "day") Color(0xFF5F6E66) else fg.copy(alpha = 0.68f)
    val card = when (theme) {
        "day" -> Color(0xFFFFFCF5)
        "night" -> Color(0xFF1A2621)
        else -> Color(0xFF1E5141)
    }
    val now = vm.now
    val snapshot = vm.snapshot
    val ov = snapshot.overview
    val today = vm.repository.today(now)
    val elapsed = if (ov.anchor > 0 && now > ov.anchor) now - ov.anchor else 0L
    val planned = ov.anchor > now
    val stage = growthStageFor(vm.growthPeakDays)
    val nextNode = vm.content.timeline.firstOrNull { it.start > elapsed }
    val goal = remember(vm.dataRevision) { vm.repository.getGoals().firstOrNull { !it.isDone } }
    val craveItems = remember(vm.dataRevision) { vm.repository.getCravings(5000) }
    val known = craveItems.count { it.resisted == 0 || it.resisted == 1 }
    val wins = craveItems.count { it.resisted == 1 }
    val step = dailyStepFor(today, vm.repository.v3Get("dailyStepIndex.$today", "0").toIntOrNull() ?: 0).take(22)
    val tiles = ArrayList<Pair<String, String>>()
    if (growth) tiles += "成长阶段" to "${stage.name} · 第 ${stage.index + 1} 阶段"
    if (health) tiles += "身体的下一步" to (if (planned) "出发后开始参考" else nextNode?.let { "${it.category} · ${it.title}" } ?: "有明确时间参考的节点已走过")
    if (wish && snapshot.estimatesEnabled) goal?.let {
        val pct = (it.progress * 100).toInt()
        tiles += "现在的心愿" to (if (showWishName) "${it.icon} ${it.title} · $pct%" else "正在靠近 · $pct%")
    }
    if (money && snapshot.estimatesEnabled) tiles += "预计节省" to "${formatMoney(ov.moneySaved, 0)} · 少吸 ${ov.cigarettesAvoided} 支"
    if (totalDays) tiles += "累计无烟日" to "${ov.totalDays} 天"
    if (urge) tiles += "烟瘾抵抗" to if (known > 0) "扛过 $wins / $known 次" else "还没有带结果的记录"
    if (smallStep) tiles += "今日一小步" to step
    if (personalReason && snapshot.personalMotivation.isNotBlank()) tiles += "给自己的话" to snapshot.personalMotivation.take(50)

    Box(
        modifier = Modifier.fillMaxSize().background(bg)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { controlsVisible = true; controlsEpoch += 1 },
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
            val wide = maxWidth >= 700.dp
            if (wide) {
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1.05f), horizontalAlignment = Alignment.Start) {
                        DisplayHero(now, ov.anchor, elapsed, planned, fg, muted, accent, showDate, today)
                        if (growth) {
                            Spacer(Modifier.height(4.dp))
                            GrowthTree(stageIndex = stage.index, modifier = Modifier.size(width = 220.dp, height = 190.dp))
                        }
                    }
                    Column(Modifier.weight(0.95f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        tiles.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { (label, value) -> DisplayTile(label, value, card, fg, muted, accent, Modifier.weight(1f)) }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        if (brandFooter) Text("QuitSmoke · 留在本机", color = muted, style = MaterialTheme.typography.labelSmall)
                    }
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    DisplayHero(now, ov.anchor, elapsed, planned, fg, muted, accent, showDate, today)
                    if (growth) {
                        Spacer(Modifier.height(2.dp))
                        GrowthTree(stageIndex = stage.index, modifier = Modifier.size(width = 150.dp, height = 125.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    tiles.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { (label, value) -> DisplayTile(label, value, card, fg, muted, accent, Modifier.weight(1f)) }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    if (brandFooter) Text("QuitSmoke · 全部数据留在本机", color = muted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
        if (controlsVisible) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 20.dp, start = 20.dp, end = 20.dp),
                shape = RoundedCornerShape(22.dp),
                color = card.copy(alpha = 0.96f),
                contentColor = fg,
                shadowElevation = 8.dp,
            ) {
                Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { controlsVisible = false; presenting = false }) { Text("设置", color = fg) }
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .pointerInput(antiMistouch, presenting) {
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    val up = withTimeoutOrNull(1200L) { waitForUpOrCancellation() }
                                    if (up == null) {
                                        if (currentEvent.changes.any { it.pressed }) {
                                            onBack()
                                        }
                                        // Consume the remainder of this gesture so the background
                                        // click handler cannot re-show the controls after exit.
                                        waitForUpOrCancellation()
                                    } else {
                                        if (antiMistouch) {
                                            Toast.makeText(context, "按住 1.2 秒退出展示", Toast.LENGTH_SHORT).show()
                                        } else onBack()
                                    }
                                }
                            }
                            .semantics {
                                role = Role.Button
                                contentDescription = if (antiMistouch) "长按 1.2 秒退出展示模式" else "退出展示模式"
                                onClick(label = if (antiMistouch) "退出展示模式，显示确认" else "退出展示模式") {
                                    if (antiMistouch) confirmExit = true else onBack()
                                    true
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (antiMistouch) "长按退出" else "退出展示", color = accent, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
    if (confirmExit) {
        QuitAlertDialog(
            title = "退出展示模式？",
            text = "将回到「我的」。本次展示中打开的金额、个人理由等不会保留在屏幕上。",
            confirmText = "退出",
            onConfirm = { confirmExit = false; onBack() },
            onDismiss = { confirmExit = false },
        )
    }
}

@Composable
private fun DisplayHero(now: Long, anchor: Long, elapsed: Long, planned: Boolean, fg: Color, muted: Color, accent: Color, showDate: Boolean, today: java.time.LocalDate) {
    if (showDate) Text(today.format(DateTimeFormatter.ofPattern("M月d日 EEE", Locale.CHINA)), color = muted, style = MaterialTheme.typography.labelLarge)
    Spacer(Modifier.height(8.dp))
    if (planned) {
        Text("准备出发", color = fg, style = MaterialTheme.typography.headlineMedium)
        Text(v3Duration(max(0L, anchor - now)), color = fg, fontSize = 48.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("从 ${v3DateTime(anchor)} 开始", color = muted, style = MaterialTheme.typography.bodyMedium)
    } else {
        val days = elapsed / 86400
        if (days >= 1) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.Center) {
                Text("第 $days", color = fg, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                Text(" 天", color = fg, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 7.dp))
            }
            Text(v3Clock(elapsed), color = accent, fontSize = 28.sp, fontWeight = FontWeight.Medium)
        } else {
            Text(v3Clock(elapsed), color = fg, fontSize = 51.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(5.dp))
        Text("从 ${v3DateTime(anchor)} 起", color = muted, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun DisplayTile(label: String, value: String, card: Color, fg: Color, muted: Color, accent: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.height(108.dp), shape = RoundedCornerShape(22.dp), color = card, contentColor = fg) {
        Column(Modifier.padding(horizontal = 15.dp, vertical = 12.dp), verticalArrangement = Arrangement.Center) {
            Text(label, color = accent, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(5.dp))
            Text(value, color = fg, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 3)
        }
    }
}

@Composable
private fun DisplayCheck(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChecked(!checked) }.padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = if (label.startsWith("无烟计时")) null else onChecked)
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
