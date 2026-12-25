package com.quitsmook.app.ui.v3

import android.widget.Toast
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.CRAVING_SCENES
import com.quitsmook.app.data.Checkin
import com.quitsmook.app.data.CravingDraft
import com.quitsmook.app.data.CravingItem
import com.quitsmook.app.data.sceneSuggestions
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.screens.CravingSheet
import com.quitsmook.app.ui.theme.LocalQuitPalette
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun CravingItem.toDraft(
    resisted: Int? = this.resisted,
    count: Int = this.count ?: 1,
    durationSec: Int = this.durationSec,
): CravingDraft = CravingDraft(
    id = id,
    ts = ts,
    intensity = intensity,
    intensityAfter = intensityAfter,
    triggers = triggers,
    coping = coping,
    resisted = resisted,
    durationSec = durationSec,
    mood = mood,
    source = source,
    note = note,
    count = count,
    mainScene = mainScene,
    todayCount = todayCount,
)

@Composable
fun CravingV3Screen(vm: AppViewModel, onClose: () -> Unit) {
    val palette = LocalQuitPalette.current
    val context = LocalContext.current
    val now = vm.now
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
    val todayStr = today.toString()
    val currentTotal = remember(vm.dataRevision, todayStr) { vm.repository.daySmokingTotal(todayStr) }
    val minCount = remember(vm.dataRevision, todayStr) { vm.repository.dayLockedSmoking(todayStr) }
    var intensity by rememberSaveable { mutableStateOf<Int?>(null) }
    var mainScene by rememberSaveable { mutableStateOf<String?>(null) }
    var customScene by rememberSaveable { mutableStateOf("") }
    var showAllScenes by rememberSaveable { mutableStateOf(false) }
    var todayCount by rememberSaveable { mutableIntStateOf(maxOf(minCount, currentTotal)) }
    var stage by rememberSaveable { mutableStateOf("intake") } // intake, advice, breathing, smokedDone
    var savedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var startedTs by rememberSaveable { mutableLongStateOf(vm.repository.nowSec()) }
    var breathingStartTs by rememberSaveable { mutableLongStateOf(0L) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var showCountSheet by rememberSaveable { mutableStateOf(false) }
    var episodeCount by rememberSaveable { mutableIntStateOf(1) }
    var showDetails by rememberSaveable { mutableStateOf(false) }
    var undoAvailable by rememberSaveable { mutableStateOf(false) }
    var undo by remember { mutableStateOf<(() -> Unit)?>(null) }
    val customScenes = remember(vm.dataRevision) { vm.repository.v3Get("customScenes", "").split(',').map { it.trim() }.filter { it.isNotEmpty() } }
    val sceneValue = when (mainScene) {
        "其他" -> customScene.trim().ifBlank { "其他" }
        else -> mainScene
    }
    val existingItem = remember(vm.dataRevision, savedId, stage) {
        savedId?.let { id -> vm.repository.getCravings(1000).firstOrNull { it.id == id } }
    }

    LaunchedEffect(undoAvailable) {
        if (undoAvailable) { delay(5000); undoAvailable = false; undo = null }
    }

    fun syncTodayTotal(): Boolean {
        if (todayCount == vm.repository.daySmokingTotal(todayStr)) return true
        val check = vm.repository.getCheckin(todayStr)
        val r = vm.saveCheckin(todayStr, todayCount > 0, todayCount, check?.mood, check?.cravingLevel, check?.note.orEmpty())
        if (r.isFailure) {
            error = r.exceptionOrNull()?.message ?: "今天的吸烟数量没有保存，请再试一次。"
            return false
        }
        return true
    }

    fun persistPending(): Boolean {
        if (!syncTodayTotal()) return false
        val ts = startedTs.takeIf { it > 0 } ?: vm.repository.nowSec()
        val draft = CravingDraft(
            ts = ts,
            intensity = intensity,
            triggers = listOfNotNull(sceneValue),
            resisted = null,
            mainScene = sceneValue,
            todayCount = todayCount,
            source = "v3",
        )
        val result = vm.saveCraving(draft)
        if (result.isFailure) {
            error = result.exceptionOrNull()?.message ?: "烟瘾记录没有保存。"
            return false
        }
        savedId = result.getOrThrow()
        startedTs = ts
        if (sceneValue != null && sceneValue != "其他" && !CRAVING_SCENES.any { it.label == sceneValue } && sceneValue.isNotBlank()) {
            if (!customScenes.contains(sceneValue)) {
                runCatching { vm.putExtra("customScenes", (customScenes + sceneValue).take(10).joinToString(",")) }
            }
        }
        error = null
        return true
    }

    fun saveOutcome(resisted: Int, count: Int = 1) {
        val item = existingItem ?: run { error = "没有找到这次烟瘾记录。"; return }
        val priorCheckin = vm.repository.getCheckin(todayStr)
        val priorPending = item.toDraft(resisted = null, count = 1, durationSec = 0)
        val duration = maxOf(1, (vm.repository.nowSec() - item.ts).toInt())
        val result = vm.saveCraving(item.toDraft(resisted = resisted, count = count, durationSec = duration))
        if (result.isFailure) {
            error = result.exceptionOrNull()?.message ?: "结果没有保存。"
            return
        }
        error = null
        if (resisted == 0) {
            undo = {
                vm.saveCraving(priorPending)
                if (priorCheckin == null || priorCheckin.createdAt == 0L) vm.deleteCheckin(todayStr)
                else vm.saveCheckin(priorCheckin.date, priorCheckin.smoked, priorCheckin.count, priorCheckin.mood, priorCheckin.cravingLevel, priorCheckin.note)
                undo = null
                stage = "advice"
                showCountSheet = false
                undoAvailable = false
            }
            stage = "smokedDone"
            undoAvailable = true
            showCountSheet = false
        } else {
            Toast.makeText(context, "已记下。缓过来了。", Toast.LENGTH_SHORT).show()
            onClose()
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (stage) {
            "breathing" -> BreathingPracticePane(
                vm = vm,
                startTs = breathingStartTs,
                onEnd = {
                    runCatching {
                        val elapsed = maxOf(1, vm.repository.nowSec() - breathingStartTs).toInt()
                        vm.saveBreathingSession(breathingStartTs, elapsed.coerceAtMost(180), (elapsed / 10).coerceAtLeast(1), "4·6")
                    }
                    stage = "advice"
                },
            )
            "smokedDone" -> SmokedDonePane(
                vm = vm,
                undoAvailable = undoAvailable,
                onUndo = { undo?.invoke() },
                onClose = onClose,
            )
            else -> {
                Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 20.dp).navigationBarsPadding()) {
                    V3TopBar(
                        title = "烟瘾来袭",
                        subtitle = if (stage == "intake") "先记下这一刻，不用马上做决定。" else "先做一件小事，再决定下一步。",
                        onBack = onClose,
                    )
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (stage == "intake") {
                            val motivation = vm.snapshot.personalMotivation
                            if (motivation.isNotBlank()) {
                                Text("你曾说：${motivation.take(40)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("此刻有多想抽？", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            V3Intensity(selected = intensity, onSelect = { intensity = it })
                            Text("现在是在什么场景？", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("单选，可不选；选完后下面会出现一条当地的小建议。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            val visible = if (showAllScenes) CRAVING_SCENES else CRAVING_SCENES.take(8)
                            V3ChipFlow(labels = visible.map { it.label }, selected = mainScene, onSelect = { mainScene = it; error = null })
                            if (!showAllScenes) {
                                TextButton(onClick = { showAllScenes = true }, contentPadding = PaddingValues(0.dp)) { Text("更多场景（+8）") }
                            } else {
                                TextButton(onClick = { showAllScenes = false }, contentPadding = PaddingValues(0.dp)) { Text("收起场景") }
                            }
                            if (mainScene == "其他") {
                                QuitTextField(value = customScene, onValueChange = { customScene = it.take(20) }, label = "写下你的场景（可选）", placeholder = "比如：接完电话之后")
                            }
                            val preview = sceneSuggestions(sceneValue, customScenes).firstOrNull()
                            if (preview != null) {
                                V3Banner("${sceneValue ?: "此刻"} · $preview", tone = "sage")
                            }
                            Spacer(Modifier.height(2.dp))
                            Text("本次之前，今天已抽 ${todayCount} 支", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                V3Stepper(value = todayCount, onChange = { todayCount = it.coerceAtLeast(minCount); error = null }, min = minCount, max = 500)
                                Text("自动带入今天的记录，可修改", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            }
                            if (minCount > 0) {
                                Text("今天已有 $minCount 支吸烟事件记录；要更少，请先到足迹修改。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            val saved = existingItem
                            if (saved != null) {
                                val strong = intensity ?: saved.intensity
                                val scene = saved.mainScene ?: sceneValue ?: saved.triggers.firstOrNull()
                                V3Banner(
                                    listOfNotNull(
                                        scene?.let { "场景 · $it" },
                                        strong?.let { "强度 · $it/5" },
                                        "本次之前，今天已抽 ${saved.todayCount ?: todayCount} 支",
                                    ).joinToString("    "),
                                )
                                QuitCard(contentPadding = PaddingValues(18.dp)) {
                                    Text("给这个场景的一个小建议", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.height(8.dp))
                                    sceneSuggestions(scene, customScenes).forEachIndexed { i, line ->
                                        Row(Modifier.padding(vertical = 4.dp)) {
                                            Text("${i + 1}.", style = MaterialTheme.typography.bodyLarge, color = palette.accent, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(8.dp))
                                            Text(line, style = MaterialTheme.typography.bodyLarge)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text("这些只是小尝试，不是任务，也不是医疗建议。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { showDetails = true }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("＋ 更多细节（可选）") }
                                    if (vm.breathingEnabled) {
                                        TextButton(onClick = { breathingStartTs = vm.repository.nowSec(); stage = "breathing" }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                                            Icon(Icons.Rounded.SelfImprovement, null, modifier = Modifier.size(17.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("呼吸练习 · 约90秒")
                                        }
                                    }
                                }
                                error?.let { V3Banner(it, tone = "accent") }
                            }
                        }
                    }
                    if (stage == "intake") {
                        error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        PrimaryButton(
                            text = "记下，看看建议",
                            onClick = {
                                if (persistPending()) stage = "advice"
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { if (persistPending()) onClose() }, enabled = !showCountSheet) { Text("只记一下") }
                            TextButton(onClick = {
                                if (persistPending()) { stage = "advice"; episodeCount = 1; showCountSheet = true }
                            }) { Text("已经抽了？如实记一下") }
                        }
                    } else if (stage == "advice") {
                        error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftButton("缓过来了", { saveOutcome(1, 1) }, modifier = Modifier.weight(1f), height = 50.dp)
                            SoftButton("还是抽了", { episodeCount = 1; showCountSheet = true }, modifier = Modifier.weight(1f), height = 50.dp)
                            SoftButton("稍后再补", { onClose() }, modifier = Modifier.weight(1f), height = 50.dp)
                        }
                    }
                }
            }
        }
    }

    if (showCountSheet) {
        val item = existingItem
        val base = item?.todayCount ?: todayCount
        QuitBottomSheet(onDismiss = {
            showCountSheet = false
            if (stage == "intake") stage = "advice"
        }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                SheetHeading(title = "还是抽了？如实记一下就好", subtitle = "只记这一次；不需要解释，也不会被责备。")
                V3Stepper(episodeCount, { episodeCount = it }, min = 1, max = 500)
                Spacer(Modifier.height(8.dp))
                V3Banner("本次之前今天已抽 $base 支 → 记下后今天共 ${base + episodeCount} 支。")
                Spacer(Modifier.height(14.dp))
                PrimaryButton("记下", { saveOutcome(0, episodeCount) }, Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showDetails && existingItem != null) {
        CravingSheet(
            vm = vm,
            existing = existingItem,
            initialTs = existingItem.ts,
            initialDuration = existingItem.durationSec,
            initialOutcome = existingItem.resisted,
            onDismiss = {
                showDetails = false
                vm.refresh(showBadgeToast = false)
            },
            onSaved = {
                showDetails = false
                vm.refresh(showBadgeToast = false)
            },
        )
    }
}

@Composable
private fun V3Intensity(selected: Int?, onSelect: (Int?) -> Unit) {
    val labels = listOf("很轻", "轻一点", "中等", "比较强", "很强")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (n in 1..5) {
            val isSelected = selected == n
            Surface(
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(16.dp)).clickable { onSelect(if (isSelected) null else n) },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, LocalQuitPalette.current.outlineSoft),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(n.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(labels[n - 1], style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SmokedDonePane(vm: AppViewModel, undoAvailable: Boolean, onUndo: () -> Unit, onClose: () -> Unit) {
    val palette = LocalQuitPalette.current
    val total = vm.repository.daySmokingTotal(Instant.ofEpochSecond(vm.now).atZone(ZoneId.systemDefault()).toLocalDate().toString())
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(palette.sage), contentAlignment = Alignment.Center) {
            Text("✓", fontSize = 32.sp, color = palette.onSage)
        }
        Spacer(Modifier.height(16.dp))
        Text("已记下。", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Text("今天已如实记下：$total 支。", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Text("计时从 ${v3Time(vm.snapshot.overview.anchor)} 重新开始；累计无烟日与成长阶段都还在。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (undoAvailable) SoftButton("撤销", onUndo, modifier = Modifier.weight(1f))
            PrimaryButton("回到今天", onClose, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun BreathingPracticePane(vm: AppViewModel, startTs: Long, onEnd: () -> Unit) {
    val palette = LocalQuitPalette.current
    val elapsed = maxOf(0L, vm.now - startTs).coerceAtMost(90L)
    val cycleSec = 10
    val inCycle = (elapsed % cycleSec).toInt()
    val inhale = inCycle < 4
    val phase = if (inhale) "吸气" else "呼气"
    val remain = if (inhale) 4 - inCycle else cycleSec - inCycle
    val cycles = (elapsed / cycleSec).toInt()
    val target = if (inhale) 176.dp else 130.dp
    val orbSize by animateDpAsState(targetValue = target, animationSpec = androidx.compose.animation.core.tween(3800), label = "orb")
    LaunchedEffect(elapsed) {
        if (elapsed >= 90L) onEnd()
    }
    Column(
        Modifier.fillMaxSize().background(palette.heroTop).statusBarsPadding().navigationBarsPadding().padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("呼吸练习 · 约 90 秒", style = MaterialTheme.typography.titleLarge, color = palette.heroText)
        Spacer(Modifier.height(30.dp))
        Box(Modifier.size(orbSize).clip(CircleShape).background(palette.heroText.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(phase, style = MaterialTheme.typography.headlineMedium, color = palette.heroText)
                Text("$remain", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = palette.heroText)
                Text("秒", style = MaterialTheme.typography.labelMedium, color = palette.heroMuted)
            }
        }
        Spacer(Modifier.height(26.dp))
        Text("已坚持 ${v3Clock(elapsed)} · $cycles 轮", style = MaterialTheme.typography.bodyMedium, color = palette.heroMuted)
        Spacer(Modifier.height(8.dp))
        Text("不要勉强屏息；感到不适请随时停止。", style = MaterialTheme.typography.bodySmall, color = palette.heroMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        SoftButton("结束练习", onEnd, containerColor = palette.accentContainer, contentColor = palette.onAccentContainer)
    }
}
