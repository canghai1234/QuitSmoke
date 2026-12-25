package com.quitsmook.app.ui.v4

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SelfImprovement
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import com.quitsmook.app.data.CRAVING_SCENES
import com.quitsmook.app.data.Checkin
import com.quitsmook.app.data.CravingDraft
import com.quitsmook.app.data.CravingItem
import com.quitsmook.app.data.sceneSuggestions
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.QuitBottomSheet
import com.quitsmook.app.ui.components.QuitTextField
import com.quitsmook.app.ui.components.SheetHeading
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.v3.V3Stepper
import com.quitsmook.app.ui.v3.v3Clock
import com.quitsmook.app.ui.v3.v3Time
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max

private fun CravingItem.toV4Draft(resisted: Int? = this.resisted, count: Int = this.count ?: 1, durationSec: Int = this.durationSec): CravingDraft = CravingDraft(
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

/**
 * V4 craving flow: 30–60 seconds, one optional trigger, two possible next
 * actions. It does not ask "how many did you smoke today before this"; that
 * accounting belonged to the old dashboard model. A single summary line
 * (intensity/scene) is all that is mirrored back before the result.
 */
@Composable
fun V4CravingScreen(vm: AppViewModel, onClose: () -> Unit) {
    val palette = LocalQuitPalette.current
    val context = LocalContext.current
    val now = vm.now
    val today = Instant.ofEpochSecond(now).atZone(ZoneId.systemDefault()).toLocalDate()
    val todayStr = today.toString()
    var intensity by rememberSaveable { mutableStateOf<Int?>(null) }
    var mainScene by rememberSaveable { mutableStateOf<String?>(null) }
    var customScene by rememberSaveable { mutableStateOf("") }
    var showAllScenes by rememberSaveable { mutableStateOf(false) }
    var stage by rememberSaveable { mutableStateOf("intake") }
    var savedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var startedTs by rememberSaveable { mutableLongStateOf(vm.repository.nowSec()) }
    var breathingStartTs by rememberSaveable { mutableLongStateOf(0L) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var showCountSheet by rememberSaveable { mutableStateOf(false) }
    var episodeCount by rememberSaveable { mutableIntStateOf(1) }
    var undoAvailable by rememberSaveable { mutableStateOf(false) }
    var undo by remember { mutableStateOf<(() -> Unit)?>(null) }
    val customScenes = remember(vm.dataRevision) { vm.repository.v3Get("customScenes", "").split(',').map { it.trim() }.filter { it.isNotEmpty() } }
    val sceneValue = when (mainScene) {
        "其他" -> customScene.trim().ifBlank { "其他" }
        else -> mainScene
    }
    val existingItem = remember(vm.dataRevision, savedId, stage) { savedId?.let { id -> vm.repository.getCravings(1000).firstOrNull { it.id == id } } }

    LaunchedEffect(undoAvailable) {
        if (undoAvailable) { delay(5000); undoAvailable = false; undo = null }
    }

    fun persistPending(): Boolean {
        val todayTotal = vm.repository.daySmokingTotal(todayStr)
        val draft = CravingDraft(
            ts = startedTs.takeIf { it > 0 } ?: vm.repository.nowSec(),
            intensity = intensity,
            triggers = listOfNotNull(sceneValue),
            resisted = null,
            mainScene = sceneValue,
            todayCount = todayTotal,
            source = "v4",
        )
        val result = vm.saveCraving(draft)
        if (result.isFailure) {
            error = result.exceptionOrNull()?.message ?: "烟瘾记录没有保存，请再试一次。"
            return false
        }
        savedId = result.getOrThrow()
        error = null
        if (sceneValue != null && sceneValue != "其他" && !CRAVING_SCENES.any { it.label == sceneValue } && sceneValue.isNotBlank() && !customScenes.contains(sceneValue)) {
            runCatching { vm.putExtra("customScenes", (customScenes + sceneValue).take(10).joinToString(",")) }
        }
        return true
    }

    fun saveOutcome(resisted: Int, count: Int = 1) {
        val item = existingItem ?: run { error = "没有找到这次烟瘾记录。"; return }
        val priorCheckin = vm.repository.getCheckin(todayStr)
        val priorPending = item.toV4Draft(resisted = null, count = 1, durationSec = 0)
        val duration = max(1, (vm.repository.nowSec() - item.ts).toInt())
        val result = vm.saveCraving(item.toV4Draft(resisted = resisted, count = count, durationSec = duration))
        if (result.isFailure) {
            error = result.exceptionOrNull()?.message ?: "结果没有保存。"
            return
        }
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
            onClose()
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        when (stage) {
            "breathing" -> V4BreathingPane(vm, breathingStartTs) {
                runCatching {
                    val seconds = max(1, vm.repository.nowSec() - breathingStartTs).toInt()
                    vm.saveBreathingSession(breathingStartTs, seconds.coerceAtMost(180), (seconds / 10).coerceAtLeast(1), "4·6")
                }
                stage = "advice"
            }
            "smokedDone" -> V4SmokedDone(vm, undoAvailable, { undo?.invoke() }, onClose)
            else -> Column(Modifier.fillMaxSize().statusBarsPadding().imePadding().navigationBarsPadding().padding(horizontal = 24.dp)) {
                V4TopBar(
                    title = "烟瘾来了",
                    subtitle = if (stage == "intake") "先记下这一刻，不用马上做决定。" else "先试一件小事，再决定下一步。",
                    onBack = onClose,
                )
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 10.dp)) {
                    if (stage == "intake") {
                        Text(
                            "烟瘾可以在任何阶段回来——几周后、几个月后也会。它不代表前功尽弃。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(22.dp))
                        V4SectionLabel("现在有多想抽？（可不选）")
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (n in 1..5) {
                                PillTag(
                                    text = n.toString(),
                                    selected = intensity == n,
                                    onClick = { intensity = if (intensity == n) null else n; error = null },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("只是有点想", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("非常想", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(22.dp))
                        V4SectionLabel("是什么让你想抽？")
                        Spacer(Modifier.height(2.dp))
                        Text("可不选；选一个最接近的。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(9.dp))
                        val visible = if (showAllScenes) CRAVING_SCENES else CRAVING_SCENES.take(8)
                        com.quitsmook.app.ui.v3.V3ChipFlow(
                            labels = visible.map { it.label },
                            selected = mainScene,
                            onSelect = { mainScene = it; error = null },
                        )
                        TextButton(onClick = { showAllScenes = !showAllScenes }, contentPadding = PaddingValues(0.dp)) {
                            Text(if (showAllScenes) "收起场景" else "更多场景（+8）", style = MaterialTheme.typography.labelMedium)
                        }
                        if (mainScene == "其他") {
                            QuitTextField(customScene, { customScene = it.take(20) }, label = "写下你的场景（可选）", placeholder = "比如：接完电话之后")
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("先过这一会儿就好。你不需要现在决定一辈子。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val saved = existingItem
                        if (saved == null) {
                            Text("记下了。", style = MaterialTheme.typography.titleLarge)
                        } else {
                            val scene = saved.mainScene ?: sceneValue ?: saved.triggers.firstOrNull()
                            val strong = saved.intensity ?: intensity
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("已记下", style = MaterialTheme.typography.labelLarge, color = palette.success)
                                scene?.let { Text("· $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                strong?.let { Text("· 强度 $it/5", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("先做一件小事", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(5.dp))
                            Text("烟瘾像一阵浪，会起伏，也会过去。先做一件就好，不必全做。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(14.dp))
                            val suggestions = sceneSuggestions(scene, customScenes).take(2)
                            suggestions.forEachIndexed { i, line ->
                                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)), modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                                    Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
                                        Text("${i + 1}", style = MaterialTheme.typography.labelLarge, color = palette.accent, fontWeight = FontWeight.Bold, modifier = Modifier.width(22.dp))
                                        Text(line, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                            val motivation = vm.snapshot.personalMotivation
                            if (motivation.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("你写过：“${motivation.take(80)}”", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (vm.breathingEnabled) {
                                Spacer(Modifier.height(6.dp))
                                TextButton(onClick = { breathingStartTs = vm.repository.nowSec(); stage = "breathing" }, contentPadding = PaddingValues(0.dp)) {
                                    Icon(Icons.Rounded.SelfImprovement, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("可选：呼吸练习 · 约 90 秒")
                                }
                            }
                            error?.let { Spacer(Modifier.height(8.dp)); Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                }
                if (stage == "intake") {
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }
                    Button(
                        onClick = { if (persistPending()) stage = "advice" },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(18.dp),
                    ) { Text("记下这一刻", fontWeight = FontWeight.SemiBold) }
                    TextButton(onClick = { if (persistPending()) onClose() }, modifier = Modifier.fillMaxWidth()) { Text("只记一下", style = MaterialTheme.typography.labelLarge) }
                } else {
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp)) }
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Button(
                            onClick = { saveOutcome(1) },
                            modifier = Modifier.weight(1f).height(52.dp),
                            shape = RoundedCornerShape(18.dp),
                        ) { Text("缓过来了") }
                        OutlinedButton(
                            onClick = { episodeCount = 1; showCountSheet = true },
                            modifier = Modifier.weight(1f).height(52.dp),
                            shape = RoundedCornerShape(18.dp),
                        ) { Text("还是抽了") }
                    }
                    TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("稍后再说", style = MaterialTheme.typography.labelLarge) }
                }
            }
        }
    }

    if (showCountSheet) {
        QuitBottomSheet(onDismiss = { showCountSheet = false; if (stage == "intake") stage = "advice" }) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                SheetHeading(title = "还是抽了？如实记下就好", subtitle = "只记这一次，不需要解释。一次复吸不等于前功尽弃。")
                V3Stepper(episodeCount, { episodeCount = it }, min = 1, max = 500)
                Spacer(Modifier.height(10.dp))
                Text("记下后，今天的吸烟数量会按这一次更新；其他记录都保留。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Button(onClick = { saveOutcome(0, episodeCount) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp)) { Text("记下", fontWeight = FontWeight.SemiBold) }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun V4SmokedDone(vm: AppViewModel, undoAvailable: Boolean, onUndo: () -> Unit, onClose: () -> Unit) {
    val palette = LocalQuitPalette.current
    val total = vm.repository.daySmokingTotal(Instant.ofEpochSecond(vm.now).atZone(ZoneId.systemDefault()).toLocalDate().toString())
    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(68.dp).clip(CircleShape).background(palette.sage), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.CheckCircle, null, tint = palette.onSage, modifier = Modifier.size(32.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text("已记下。", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text("今天合计 ${total} 支。", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        Text("一个新的时刻从现在开始。累计无烟日和其他记录都还在。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (undoAvailable) OutlinedButton(onClick = onUndo, modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp)) { Text("撤销") }
            Button(onClick = onClose, modifier = Modifier.weight(1f), shape = RoundedCornerShape(18.dp)) { Text("回到今天") }
        }
    }
}

@Composable
private fun V4BreathingPane(vm: AppViewModel, startTs: Long, onEnd: () -> Unit) {
    val palette = LocalQuitPalette.current
    val elapsed = maxOf(0L, vm.now - startTs).coerceAtMost(90L)
    val inCycle = (elapsed % 10).toInt()
    val inhale = inCycle < 4
    val phase = if (inhale) "吸气" else "呼气"
    val remain = if (inhale) 4 - inCycle else 10 - inCycle
    val target = if (inhale) 176.dp else 130.dp
    val orbSize by animateDpAsState(targetValue = target, animationSpec = tween(3800), label = "v4orb")
    LaunchedEffect(elapsed) { if (elapsed >= 90L) onEnd() }
    Column(
        Modifier.fillMaxSize().background(palette.heroBottom).statusBarsPadding().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("呼吸练习 · 约 90 秒", style = MaterialTheme.typography.titleLarge, color = palette.heroText)
        Spacer(Modifier.height(28.dp))
        Box(Modifier.size(orbSize).clip(CircleShape).background(palette.heroText.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(phase, style = MaterialTheme.typography.headlineMedium, color = palette.heroText)
                Text("$remain", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = palette.heroText)
                Text("秒", style = MaterialTheme.typography.labelMedium, color = palette.heroMuted)
            }
        }
        Spacer(Modifier.height(24.dp))
        Text("已坚持 ${v3Clock(elapsed)} · ${(elapsed / 10).toInt()} 轮", style = MaterialTheme.typography.bodyMedium, color = palette.heroMuted)
        Spacer(Modifier.height(6.dp))
        Text("不要勉强屏息；感到不适请随时停止。", style = MaterialTheme.typography.bodySmall, color = palette.heroMuted, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        OutlinedButton(onClick = onEnd, shape = RoundedCornerShape(18.dp)) { Text("结束练习", color = palette.heroText) }
    }
}
