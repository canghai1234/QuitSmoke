package com.quitsmook.app.ui.screens

import android.widget.Toast
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quitsmook.app.data.CravingItem
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.PillTag
import com.quitsmook.app.ui.components.PrimaryButton
import com.quitsmook.app.ui.components.QuitCard
import com.quitsmook.app.ui.components.SectionHeading
import com.quitsmook.app.ui.components.SoftButton
import com.quitsmook.app.ui.theme.LocalQuitPalette
import com.quitsmook.app.ui.util.formatDigital
import kotlinx.coroutines.delay
import kotlin.math.max

private data class BreathMode(
    val label: String,
    val name: String,
    val inhale: Int,
    val hold: Int,
    val exhale: Int,
) {
    val cycle: Int get() = inhale + hold + exhale
}

private val BREATH_MODES = listOf(
    BreathMode("轻松 4·4", "4-0-4", 4, 0, 4),
    BreathMode("舒缓 4·6", "4-0-6", 4, 0, 6),
    BreathMode("深长 4·7·8", "4-7-8", 4, 7, 8),
)

private data class SheetRequest(
    val existing: CravingItem? = null,
    val ts: Long,
    val duration: Int,
    val outcome: Int?,
)

@Composable
fun RescueScreen(vm: AppViewModel, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val palette = LocalQuitPalette.current
    val stats = remember(vm.dataRevision) { vm.repository.getStats(30, vm.now) }
    val cravings = remember(vm.dataRevision) { vm.repository.getCravings(120) }
    val quote = vm.snapshot.personalMotivation.ifBlank {
        if (vm.snapshot.reasons.isNotEmpty()) "为了${vm.snapshot.reasons.joinToString("、")}"
        else "我希望能自由地选择，怎样度过这一刻。"
    }

    var modeIndex by rememberSaveable { mutableIntStateOf(1) }
    val mode = BREATH_MODES[modeIndex]
    var running by rememberSaveable { mutableStateOf(false) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    var cycles by rememberSaveable { mutableIntStateOf(0) }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var breathStart by rememberSaveable { mutableLongStateOf(0L) }
    var rescueStart by rememberSaveable { mutableLongStateOf(vm.now) }
    var rescueElapsed by rememberSaveable { mutableIntStateOf(0) }
    var sheetRequest by remember { mutableStateOf<SheetRequest?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            rescueElapsed = (vm.repository.nowSec() - rescueStart).coerceAtLeast(0L).toInt()
        }
    }
    LaunchedEffect(running, modeIndex) {
        while (running) {
            delay(1000)
            seconds++
            step++
            if (step >= mode.cycle) {
                step = 0
                cycles++
            }
        }
    }

    val phase = when {
        step < mode.inhale -> 0
        step < mode.inhale + mode.hold -> 1
        else -> 2
    }
    val phaseStart = when (phase) {
        0 -> 0
        1 -> mode.inhale
        else -> mode.inhale + mode.hold
    }
    val phaseEnd = when (phase) {
        0 -> mode.inhale
        1 -> mode.inhale + mode.hold
        else -> mode.cycle
    }
    val remainingInPhase = max(1, phaseEnd - step)
    val phaseName = listOf("吸气", "屏息", "呼气")[phase]

    fun finishBreathing() {
        if (seconds > 0 && breathStart > 0) {
            val saved = vm.saveBreathingSession(breathStart, seconds, cycles, mode.name)
            val msg = when {
                saved.isFailure -> saved.exceptionOrNull()?.message ?: "呼吸练习未保存"
                cycles > 0 -> "已记录 ${seconds / 60} 分 ${seconds % 60} 秒的呼吸练习"
                else -> "这次尝试已记下，完成一整轮后会纳入呼吸统计"
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
        running = false
        seconds = 0
        cycles = 0
        step = 0
        breathStart = 0L
    }

    fun openSheet(outcome: Int?) {
        if (seconds > 0) finishBreathing()
        sheetRequest = SheetRequest(ts = rescueStart, duration = rescueElapsed, outcome = outcome)
    }

    val latestBreath by rememberUpdatedState(
        BreathSnapshot(breathStart, seconds, cycles, mode.name),
    )
    DisposableEffect(Unit) {
        onDispose {
            val state = latestBreath
            if (state.seconds > 0 && state.startTs > 0) {
                vm.saveBreathingSession(state.startTs, state.seconds, state.cycles, state.mode)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(top = 14.dp)
            .padding(bottom = 118.dp),
    ) {
        Column(Modifier.padding(horizontal = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "PAUSE · 应对此刻",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.accent,
                    letterSpacing = 1.5.sp,
                )
                Spacer(Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(50), color = palette.accentContainer, contentColor = palette.onAccentContainer) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Rounded.AccessTime, contentDescription = null, modifier = Modifier.size(14.dp))
                        Text("已陪自己 ${formatDigital(rescueElapsed.toLong())}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("先别急，\n给自己 90 秒。", style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(8.dp))
            Text(
                "冲动像一阵浪。它会到达顶点，也会慢慢退去。你不需要马上做任何决定。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))

            QuitCard(
                color = palette.sage,
                border = false,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BREATH_MODES.forEachIndexed { index, item ->
                        PillTag(
                            text = item.label,
                            selected = index == modeIndex,
                            enabled = seconds == 0 && !running,
                            onClick = {
                                modeIndex = index
                                step = 0
                                cycles = 0
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                BreathingOrb(
                    running = running,
                    hasProgress = seconds > 0,
                    phase = phase,
                    remainingInPhase = remainingInPhase,
                    phaseName = phaseName,
                    mode = mode,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
                Text(
                    when {
                        running -> "把注意力放在这一口气上，不必勉强屏息，不舒服就停下。"
                        seconds > 0 -> "练习已暂停。准备好了，随时继续。"
                        else -> "找一个舒服的坐姿，肩膀放松。跟着圆点慢慢吸气、呼气。"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.onSage.copy(alpha = 0.82f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                if (seconds > 0) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "已坚持 ${formatDigital(seconds.toLong())}  ·  ${cycles} 轮",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onSage,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PrimaryButton(
                        text = when {
                            running -> "暂停"
                            seconds > 0 -> "继续练习"
                            else -> "开始呼吸练习"
                        },
                        onClick = {
                            if (!running && seconds == 0) {
                                breathStart = vm.repository.nowSec()
                                step = 0
                                cycles = 0
                            }
                            running = !running
                        },
                        modifier = Modifier.weight(1f),
                        icon = if (running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        height = 50.dp,
                    )
                    if (seconds > 0) {
                        SoftButton(
                            text = "结束并记录",
                            onClick = ::finishBreathing,
                            modifier = Modifier.width(125.dp),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary,
                            height = 50.dp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            QuitCard(
                color = palette.goldSoft,
                border = false,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.FormatQuote, contentDescription = null, tint = palette.gold, modifier = Modifier.size(21.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("想想自己的理由", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(7.dp))
                Text(quote, style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    stats.insight,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(Modifier.height(24.dp))
            Text("这一次，想怎么记？", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(5.dp))
            Text(
                "真实比完美更有帮助。无论结果如何，你都更了解自己了一点。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                text = "我已经扛过去了",
                onClick = { openSheet(1) },
                icon = Icons.Rounded.CheckCircle,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(9.dp))
            SoftButton(
                text = "我吸烟了，如实记下",
                onClick = { openSheet(0) },
                icon = Icons.Rounded.EditNote,
                modifier = Modifier.fillMaxWidth(),
                containerColor = palette.accentContainer,
                contentColor = palette.onAccentContainer,
            )
            TextButton(onClick = { openSheet(null) }, modifier = Modifier.fillMaxWidth()) {
                Text("先只记下这次冲动，稍后再补充", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(18.dp))
            SectionHeading(
                eyebrow = "WHAT HAPPENED BEFORE",
                title = "最近的烟瘾记录",
                subtitle = if (cravings.isNotEmpty()) "记录不是审判，是给自己的使用说明书。" else null,
                actionText = if (cravings.isNotEmpty()) "查看全部" else null,
                onAction = if (cravings.isNotEmpty()) ({ onNavigate("craving_history") }) else null,
            )
            Spacer(Modifier.height(11.dp))
            if (cravings.isEmpty()) {
                QuitCard {
                    Text(
                        "还没有记录。下一次冲动来时，我们一起把它写下来。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                cravings.take(3).forEachIndexed { index, craving ->
                    if (index > 0) Spacer(Modifier.height(9.dp))
                    CravingRecordCard(craving, onClick = {
                        sheetRequest = SheetRequest(craving, craving.ts, craving.durationSec, craving.resisted)
                    })
                }
            }
        }
    }

    sheetRequest?.let { request ->
        CravingSheet(
            vm = vm,
            existing = request.existing,
            initialTs = request.ts,
            initialDuration = request.duration,
            initialOutcome = request.outcome,
            onDismiss = { sheetRequest = null },
            onSaved = { sheetRequest = null },
        )
    }
}

private data class BreathSnapshot(
    val startTs: Long,
    val seconds: Int,
    val cycles: Int,
    val mode: String,
)

@Composable
private fun BreathingOrb(
    running: Boolean,
    hasProgress: Boolean,
    phase: Int,
    remainingInPhase: Int,
    phaseName: String,
    mode: BreathMode,
    modifier: Modifier = Modifier,
) {
    val palette = LocalQuitPalette.current
    val orbPrimary = MaterialTheme.colorScheme.primary
    val idle = !running && !hasProgress
    val targetScale = when {
        idle || (!running && hasProgress) -> 0.8f
        phase == 2 -> 0.62f
        else -> 1f
    }
    val animationMillis = when {
        !running -> 450
        phase == 0 -> mode.inhale * 1000
        phase == 1 -> 250
        else -> mode.exhale * 1000
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = animationMillis, easing = FastOutSlowInEasing),
        label = "breathingOrbScale",
    )
    Box(modifier = modifier.size(250.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            orbPrimary.copy(alpha = 0.22f),
                            orbPrimary.copy(alpha = 0.06f),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
                drawCircle(
                    color = orbPrimary.copy(alpha = 0.22f),
                    radius = radius - 1.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
                drawCircle(
                    color = palette.accent.copy(alpha = 0.34f),
                    radius = radius - 17.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                )
                val innerRadius = radius - 36.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.heroBottom, palette.heroTop),
                        center = Offset(size.width * 0.35f, size.height * 0.28f),
                        radius = innerRadius * 1.4f,
                    ),
                    radius = innerRadius,
                    center = center,
                )
                drawCircle(
                    color = palette.heroText.copy(alpha = 0.12f),
                    radius = innerRadius - 12.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                idle -> {
                    Text("慢下来", style = MaterialTheme.typography.headlineSmall, color = palette.heroText)
                    Spacer(Modifier.height(3.dp))
                    Text("跟随圆点呼吸", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                }
                !running -> {
                    Text("停一停", style = MaterialTheme.typography.headlineSmall, color = palette.heroText)
                    Spacer(Modifier.height(3.dp))
                    Text("已暂停 · 随时继续", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                }
                else -> {
                    Text(phaseName, style = MaterialTheme.typography.labelLarge, color = palette.heroMuted)
                    Text(
                        remainingInPhase.toString(),
                        style = MaterialTheme.typography.displayMedium,
                        color = palette.heroText,
                    )
                    Text("秒", style = MaterialTheme.typography.labelSmall, color = palette.heroMuted)
                }
            }
        }
    }
}
