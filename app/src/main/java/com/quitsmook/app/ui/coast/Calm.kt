package com.quitsmook.app.ui.coast

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.quitsmook.app.R
import com.quitsmook.app.data.*
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.util.showTimePicker
import java.time.*
import java.util.Locale

import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import android.app.Activity
import android.os.SystemClock
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

@Composable fun CountSheet(vm: AppViewModel, requestedDate: String, added: Boolean, close: () -> Unit,
    onFinish: () -> Unit = {}, start: Long = 0L) {
    val context = LocalContext.current
    val repo = vm.repository
    // Keep the original day attached to an open editor across midnight and rotation.
    val date = rememberSaveable { requestedDate }
    val old = remember(date) { repo.getCheckin(date) }
    val locked = remember(date) { repo.dayLockedSmoking(date) }
    val min = if (added) 1 else locked
    val max = if (added) 500 - (old?.count ?: 0) else 500
    var value by rememberSaveable { mutableIntStateOf(if (added) 1 else old?.count ?: if (date == repo.today().toString()) 1 else 0) }
    var time by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    val isToday = date == repo.today(vm.now).toString()
    val extra = added || value > (old?.count ?: 0)
    val title = if (added) "这次抽了几支？" else (if (isToday) "今天" else date) + "一共抽了几支？"
    fun submit(clear: Boolean = false) {
        if (submitted) return
        if (requestedDate != date || (added && !isToday)) { error="已跨日，请重新打开面板核对时间";return }
        val ts = if (time.isNotBlank() && extra && !clear) repo.parseTime(date,time) else null
        val now = repo.nowSec()
        val draft = if (added) CravingDraft(ts = ts ?: now, resisted = 0,count = value,source = "coast",
            todayCount = (old?.count ?: 0) + value, durationSec = (now-start).coerceIn(0L,86400L).toInt()) else null
        val result = repo.recordDay(date, if (clear) null else value,ts,draft,old,note)
        if (result.isFailure) {error=result.exceptionOrNull()?.message ?: "请核对记录";return}
        submitted = true
        vm.finishDay(result) {
            when {
                clear -> "已取消当天打卡"
                value == 0 -> "已记下 · 累计无烟 ${it.overview.totalDays} 天"
                else -> "已记 ${repo.daySmokingTotal(date)} 支 · 保留 ${it.overview.totalDays} 个无烟日"
            }
        }
        close();onFinish()
    }
    Sheet(title,close) {
        Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.SpaceAround) {
            FilledTonalIconButton({ value--;error="" },enabled = value > min) { Icon(Icons.Rounded.Remove,"减少一支") }
            Text("$value 支",fontSize = 34.sp,fontWeight = FontWeight.Bold)
            FilledTonalIconButton({ value++;error="" },enabled = value < max) { Icon(Icons.Rounded.Add,"增加一支") }
        }
        if (min < max) {
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0, 1, 2, 3, 5, 10).filter { it in min..max }.forEach { n ->
                    Surface(onClick = {value=n;error=""}, modifier=Modifier.weight(1f).heightIn(min=44.dp),
                        shape=RoundedCornerShape(14.dp),color=if(value==n) colors.primaryContainer else colors.surfaceVariant) {
                        Box(contentAlignment=Alignment.Center) { Text(n.toString(), color=if(value==n) colors.primary else muted,
                            fontWeight=FontWeight.Bold) }
                    }
                }
            }
        }
        if (extra) {
            TextButton({
                showTimePicker(context, if (time.isNotEmpty()) LocalTime.parse(time) else if (isToday) LocalTime.now() else LocalTime.of(23,59)) {
                    time=it.format(DateTimeFormatter.ofPattern("HH:mm"));error=""
                }
            }) { Text("最后一支　"+time.ifEmpty { if (isToday) "刚刚" else "当天结束" }+"　›") }
        }
        if (!added && locked>0) Caption("已有 $locked 支来自烟瘾记录。需要减少时，请到全部记录的「烟瘾」页核对。")
        if (added) Heading("今天合计 ${value+(old?.count ?: 0)} 支")
        Caption(if (value > 0) "按最后一支重新计时。其他日期的无烟记录和徽章都在。" else "将记为当天无烟。")
        if (!added && (!isToday || old != null)) {
            var expanded by rememberSaveable { mutableStateOf(note.isNotEmpty()) }
            if (expanded) OutlinedTextField(note,{ if (it.length<=2000) note=it },Modifier.fillMaxWidth(),label={Text("日记（可选）")})
            else TextButton({ expanded=true }) {Text("写一句日记")}
        }
        if (requestedDate != date) Caption("已跨日，请关闭后重新选择日期。",colors.error)
        else if (error.isNotEmpty()) Caption(error,colors.error)
        if (requestedDate == date) Action(when { added -> "记下这 $value 支"; value == 0 -> "确认当天没抽"; else -> "确认当天共 $value 支" },Modifier.fillMaxWidth()) {submit()}
        if (requestedDate == date && !added && old != null && locked == 0) TextButton({ confirming=true }) { Text("取消当天打卡",color=colors.error) }
    }
    if (confirming) {
        AlertDialog(onDismissRequest={confirming=false},title={Text("取消这天的打卡？")},
            text={Text(if (old?.note?.isNotBlank()==true || note.isNotBlank())
                "这天的日记也会一并删除。如果只是改支数，请返回修改。"
                else "这天会变成未记录，相关的打卡支数也会移除。")},
            confirmButton={TextButton({ confirming=false;submit(true) }) {Text("确认取消打卡",color=colors.error)}},
            dismissButton={TextButton({confirming=false}) {Text("保留记录")}})
    }
}

@Composable fun Calm(vm: AppViewModel, close: () -> Unit) {
    val repo = vm.repository
    val session = vm.snapshot.overview.sessionId
    val previous = remember { vm.pausedRound?.takeIf { it.canResume(session, SystemClock.elapsedRealtime()) } }
    val start = rememberSaveable { previous?.started ?: repo.nowSec() }
    var until by rememberSaveable { mutableLongStateOf(previous?.deadline ?: (SystemClock.elapsedRealtime()+180000)) }
    var seconds by remember { mutableIntStateOf(previous?.remaining(SystemClock.elapsedRealtime()) ?: 180) }
    var tip by rememberSaveable { mutableIntStateOf(previous?.tip ?: 0) }
    var overlay by rememberSaveable { mutableStateOf("") }
    var practice by rememberSaveable { mutableLongStateOf(0L) }
    var done by rememberSaveable { mutableStateOf(false) }
    val planned = start < vm.snapshot.overview.start
    LaunchedEffect(until,tip,done) {
        if (!done && until > SystemClock.elapsedRealtime()) vm.saveRound(CalmRound(session,start,until,tip))
    }
    val recommendation = remember(start) { vm.recommendedReading(inCalm=true) }
    val view = LocalView.current
    val dark = night
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val system = window?.let { WindowCompat.getInsetsController(it,view) }
        system?.isAppearanceLightStatusBars = false
        system?.isAppearanceLightNavigationBars = false
        onDispose { system?.isAppearanceLightStatusBars = !dark;system?.isAppearanceLightNavigationBars = !dark }
    }
    LaunchedEffect(until) {
        do {
            seconds=((until-SystemClock.elapsedRealtime()+999)/1000).toInt().coerceIn(0,180)
            delay(250)
        } while (seconds > 0)
    }
    val tips = listOf(vm.snapshot.personalMotivation.take(80).ifBlank { "先把烟放远一点，换个地方坐坐。" },
        "去洗把脸，感受一下水温。","倒杯水，给双手找点事做。","离开烟味，走到窗边看看远处。","起身活动一下，给朋友发条消息。")
    val label = "%02d:%02d".format(Locale.US,seconds/60,seconds%60)
    fun leave() { if (!done) { done=true;vm.saveRound(null);close() } }
    fun minimize() {
        if (done) return
        done=true
        vm.saveRound(if (until > SystemClock.elapsedRealtime()) CalmRound(session,start,until,tip) else null)
        close()
    }
    BackHandler(overlay.isEmpty()) { minimize() }
    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xff103447),Color(0xff08625f))))
        .systemBarsPadding()) {
        val small = maxHeight < 630.dp
        val size = if (small) 140.dp else 188.dp
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = 20.dp,vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ minimize() }) {Icon(Icons.Rounded.KeyboardArrowDown,"收起缓冲",tint = Color.White)}
                Text(if (planned) "准备期练习" else "给自己三分钟",Modifier.weight(1f),textAlign = TextAlign.Center,color = Color.White)
                Spacer(Modifier.width(48.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (seconds==0) "现在感觉怎么样？" else "先慢下来，陪你一会儿",fontSize = 24.sp,fontWeight = FontWeight.Bold,color = Color.White)
                Spacer(Modifier.height(10.dp))
                Text(if (seconds==0) "还需要一点时间，就再来一轮。" else tips[tip],color = Color(0xffc5e7df),fontSize = 15.sp,textAlign = TextAlign.Center)
            }
            Box(Modifier.padding(vertical = if(small) 8.dp else 16.dp).size(size+36.dp).border(1.dp,Color.White.copy(.12f),CircleShape)
                .padding(10.dp).border(1.dp, Color.White.copy(.2f),CircleShape),Alignment.Center) {
                CircularProgressIndicator({seconds/180f},Modifier.size(size),color = Color(0xff9ffadb),strokeWidth = 3.dp,trackColor = Color.White.copy(.14f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label,color = Color.White,fontSize = if (small) 36.sp else 44.sp,fontWeight = FontWeight.Bold)
                    Caption(if (seconds==0) "这一轮结束了" else "随时可以结束",Color.White)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton({overlay="read"}) {Icon(Icons.Rounded.MenuBook,null,Modifier.size(19.dp),tint=Color(0xff9ffadb));Text("  读篇短文",color = Color.White)}
                    TextButton({practice=repo.nowSec();overlay="practice"}) {Icon(Icons.Rounded.Air,null,Modifier.size(19.dp),tint=Color(0xff9ffadb));Text("  呼吸练习",color = Color.White)}
                }
                Button({
                    if (planned) leave()
                    else if (!done) {
                        val now = repo.nowSec()
                        val draft = CravingDraft(ts=now, resisted=1,source="coast",durationSec=(now-start).coerceIn(0L,86400L).toInt(),
                            todayCount=repo.daySmokingTotal(repo.dateAt(now)))
                        if (vm.finishDay(repo.recordDay(repo.dateAt(now),null,draft=draft)) {
                            "又挺过一次 · 累计 ${it.overview.resistedCount} 次"
                        }) leave()
                    }
                },Modifier.fillMaxWidth().heightIn(min = 52.dp),shape=RoundedCornerShape(16.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=Color(0xffb1f5de),contentColor=ink)) {
                    Text(if (planned) "完成练习" else "缓过来了，没抽",fontSize = 17.sp,fontWeight = FontWeight.Bold)
                }
                OutlinedButton({if (seconds==0) until=SystemClock.elapsedRealtime()+180000 else tip=(tip+1)%tips.size},
                    Modifier.fillMaxWidth().heightIn(min=48.dp),shape = RoundedCornerShape(16.dp)) {
                    Text(if (seconds==0) "再陪我三分钟" else "换个小动作",color = Color.White)
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton({leave()}) {Text("结束，不记录",color = Color.White)}
                    if (!planned) TextButton({overlay="smoke"}) {Text("还是抽了",color = Color.White)}
                }
            }
        }
    }
    when (overlay) {
        "smoke" -> CountSheet(vm,repo.today(vm.now).toString(),true,{overlay=""},{leave()},start)
        "read" -> Reader(vm,recommendation,{overlay=""},timer=label)
        "practice" -> Sheet("自然呼吸",{overlay=""}) {
            val sec=(vm.now-practice).coerceIn(0,180).toInt()
            val fraction = (sec % 10 + 1) / 10f
            val scale by androidx.compose.animation.core.animateFloatAsState(
                if(sec>=180) .65f else if (fraction<.4f) .65f+fraction*.875f else 1f-(fraction-.4f)*.58333f,
                animationSpec = androidx.compose.animation.core.tween(1000, easing=androidx.compose.animation.core.LinearEasing), label="呼吸节奏")
            Box(Modifier.fillMaxWidth().height(148.dp),Alignment.Center) {
                Box(Modifier.size((140 * scale).dp).background(colors.primaryContainer,CircleShape))
                Box(Modifier.size((108 * scale).dp).background(mint,CircleShape),Alignment.Center) {
                    Icon(Icons.Rounded.Air,null,Modifier.size(36.dp),tint=Color.White)
                }
            }
            Heading("${sec} 秒 · "+when {sec>=180->"练习结束";sec%10<4->"轻轻吸气";else->"慢慢呼气"})
            LinearProgressIndicator({sec/180f},Modifier.fillMaxWidth())
            Caption("按舒服的节奏呼吸，不用憋气。不适时随时停止。满 10 秒可以记录一轮。")
            Button({
                if (!planned) vm.saveBreathingSession(practice,sec,sec/10,"coast").onFailure {vm.notifyUser("练习未保存")}
                overlay=""
            },Modifier.fillMaxWidth(),enabled=sec>=10) {Text("完成练习")}
        }
    }
}

fun AppViewModel.recommendedReading(inCalm: Boolean = false): Reading {
    val cutoff = repository.midnight(repository.today().minusDays(6))
    return content.recommend(snapshot.overview, repository.getCravings().filter { it.ts >= cutoff }, inCalm)
}
