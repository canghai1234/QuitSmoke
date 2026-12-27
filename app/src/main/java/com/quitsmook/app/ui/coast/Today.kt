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

import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.quitsmook.app.ui.util.showDatePicker
import com.quitsmook.app.ui.v3.v3DateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

@Composable fun Welcome(vm: AppViewModel, busy: Boolean, error: String?, onError: (String) -> Unit, restore: () -> Unit) {
    val context = LocalContext.current
    fun start(ts: Long) {
        if (busy || vm.snapshot.ready) return
        vm.completeOnboarding(mapOf("quitDateTime" to ts, "estimateEnabled" to false))
            .onFailure { onError(it.message ?: "计划未保存") }
    }
    fun pick(future: Boolean) {
        val day = LocalDate.now().plusDays(if (future) 1 else -1)
        showDatePicker(context,day) { d ->
            showTimePicker(context, LocalTime.now()) { time ->
                val ts = d.atTime(time).atZone(ZoneId.systemDefault()).toEpochSecond()
                if ((ts > vm.repository.nowSec()) != future) onError(if (future) "请选择未来时间" else "请选择过去的时间")
                else start(ts)
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment = Alignment.TopCenter) {
        val height = (maxHeight * .54f).coerceIn(305.dp,550.dp)
        Column(Modifier.widthIn(max = 600.dp).fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Box(Modifier.fillMaxWidth().height(height)) {
                Scene(Modifier.matchParentSize())
                Column(Modifier.statusBarsPadding().padding(24.dp)) {
                    Text("从这一刻开始",fontWeight = FontWeight.Bold,color = skyInk,fontSize = 28.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("记住每一次没点燃的烟。",color = skyInk)
                }
            }
            Column(Modifier.padding(22.dp),horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (error != null) Caption(error,colors.error)
                Action("现在开始",Modifier.fillMaxWidth()) { start(vm.repository.nowSec()) }
                Action("已经开始了，选个时间",Modifier.fillMaxWidth(),false) { pick(false) }
                TextButton({ pick(true) }) { Text("选一个未来的出发日") }
                TextButton(restore, enabled = !busy) { Text(if (busy) "正在恢复…" else "从本地备份恢复") }
                Caption("无需注册 · 记录仅保存在本机")
            }
        }
    }
}

@Composable fun Today(vm: AppViewModel, open: (String) -> Unit) {
    val snap = vm.snapshot
    val overview = snap.overview
    val now = vm.now
    val date = vm.repository.today(now)
    val planned = now < overview.start
    val elapsed = abs(now - overview.anchor)
    val firstDay = vm.repository.dateAt(overview.start) == date.toString() && overview.totalSessions <= 1
    val today = remember(vm.dataRevision, date) { vm.repository.getCheckin(date.toString()) }
    var dialog by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(vm.requestDayEditor) {
        if (vm.requestDayEditor) {
            if (!planned) dialog = "edit"
            vm.requestDayEditor = false
        }
    }
    val awards = remember(snap) { snap.badges.filter { it.unlocked }.sortedWith(recentBadges) }
    val phase = vm.content.phase(if (planned) 0 else elapsed)
    val next = snap.badges.nextTimeGoal(elapsed)
    val quiet = snap.quietHome(now)
    val annual = if (next == null) nextAnniversary(overview.anchor, now, annual = true) else null
    val target = next?.target ?: (requireNotNull(annual).at - overview.anchor)
    val goal = next?.def?.description?.substringAfter(' ') ?: requireNotNull(annual).label
    val resume = vm.pausedRound?.takeIf {
        it.canResume(overview.sessionId, android.os.SystemClock.elapsedRealtime())
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val inset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val compact = maxHeight < 680.dp
        val showWeek = maxHeight >= 620.dp && density.fontScale <= 1.2f
        val large = density.fontScale > 1.2f
        var body by remember { mutableStateOf(410.dp) }
        val heroHeight = (maxHeight - body - 40.dp).coerceIn(inset + (if (large && compact && quiet) 176.dp else if (large && compact) 210.dp else if (compact) 202.dp else 250.dp),520.dp)
        val scroll = rememberScrollState()
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
                Box(Modifier.fillMaxWidth().heightIn(min = heroHeight - 28.dp)) {
                    Scene(Modifier.matchParentSize().layout { measurable, constraints ->
                        val image = measurable.measure(androidx.compose.ui.unit.Constraints.fixed(constraints.maxWidth, constraints.maxHeight + 28.dp.roundToPx()))
                        layout(constraints.maxWidth, constraints.maxHeight) { image.place(0, 0) }
                    })
                    if (compact || large) {
                        val veil = if (night) Color(0xff103d50) else Color(0xffc4f1fa)
                        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(veil.copy(.65f),Color.Transparent))))
                    }
                    Column(Modifier.statusBarsPadding().padding(horizontal = 20.dp).padding(bottom=10.dp)) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("今天", fontSize = 26.sp,color = skyInk,fontWeight = FontWeight.Bold)
                            Text(date.format(DateTimeFormatter.ofPattern(if(large) "M月d日" else "M 月 d 日 · E",Locale.CHINA)),Modifier.weight(1f).padding(start = 12.dp),fontSize = 14.sp,color = skyInk)
                            IconButton({ vm.selectedDate = null; open("footprints") }) {
                                Box(Modifier.size(38.dp).background(Color.White.copy(.65f),CircleShape),Alignment.Center) {
                                    Icon(Icons.Rounded.CalendarMonth,"全部记录",Modifier.size(21.dp),tint = ink)
                                }
                            }
                        }
                        if (!compact) Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Air,null,Modifier.size(20.dp),tint = skyInk)
                            Text(when {planned -> "距离出发"; today?.smoked == true -> "距上次吸烟";else -> "连续无烟"},
                                Modifier.padding(start = 6.dp),fontSize = 15.sp,fontWeight = FontWeight.SemiBold,color = skyInk)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val days = elapsed / 86400
                            if (days > 0) {
                                Text(days.toString(), Modifier.alignByBaseline(), color = skyInk, fontWeight = FontWeight.Bold,
                                    fontSize = when { days > 999 || large -> 36.sp; compact || days > 99 -> 48.sp; else -> 62.sp })
                                Text("天",Modifier.alignByBaseline().padding(horizontal = 6.dp),fontSize = 18.sp,color = skyInk,fontWeight = FontWeight.Bold)
                            }
                            Text(clock(elapsed),Modifier.alignByBaseline(),fontWeight = FontWeight.SemiBold,
                                fontSize = if (days == 0L) (if (large || compact) 36 else 46).sp else (if (large || compact || days>999) 19 else if (days>99) 21 else 25).sp,
                                color = skyInk, style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"))
                        }
                        Row(Modifier.clip(CircleShape).background(Color.White.copy(.8f)).clickable { if (planned) open("plan") else dialog="target" }
                            .padding(horizontal = 10.dp,vertical = 6.dp),verticalAlignment = Alignment.CenterVertically) {
                            if (planned) Icon(Icons.Rounded.Flag,null,Modifier.size(16.dp),tint = ink)
                            else CircularProgressIndicator({ elapsed.toFloat()/target }, Modifier.size(16.dp),
                                color = mint, trackColor = mint.copy(.18f), strokeWidth = 3.dp)
                            Text(if (planned) v3DateTime(overview.start) else " 下一站 · $goal",color = ink,fontSize = 13.sp)
                            Icon(Icons.Rounded.ChevronRight,null,Modifier.size(16.dp),tint = ink)
                        }
                    }
                }
                Column(Modifier.onSizeChanged { body = with(density) { it.height.toDp() } }
                    .padding(horizontal = if (compact) 12.dp else 16.dp).padding(bottom = if (compact) 6.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)) {
                    if (planned) {
                        Panel {
                            Heading("出发前，先试一次")
                            Caption("想抽烟时点下方按钮，提前熟悉一下。练习不计入正式记录。")
                            Action("现在就开始",Modifier.fillMaxWidth()) { dialog="start" }
                            TextButton({ open("reminder") }) { Text("设置本地提醒") }
                        }
                    } else {
                        val summary: @Composable () -> Unit = {
                            Panel(padding = if (compact) 9.dp else 12.dp, gap = if (compact) 6.dp else 10.dp) {
                                if (quiet) {
                                    val mark = nextAnniversary(overview.anchor, now)
                                    val daysLeft = mark.date.toEpochDay() - date.toEpochDay()
                                    val last = vm.repository.dateAt(mark.previous)
                                    val celebrate = mark.months > 1 && last == date.toString()
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { open("journey") }
                                        .padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                            Caption(if (celebrate) "今天是你的纪念日" else "下个纪念日", colors.primary)
                                            Heading(if (celebrate) "无烟满 ${mark.copy(months=mark.months-1).label}" else "无烟满 ${mark.label}")
                                            Caption(if (celebrate) "去回顾这一路" else if (daysLeft == 0L) "今天 ${v3DateTime(mark.at).takeLast(5)}" else "${mark.date.monthValue} 月 ${mark.date.dayOfMonth} 日  ·  还有 $daysLeft 天")
                                        }
                                        Box(Modifier.size(52.dp),Alignment.Center) {
                                            CircularProgressIndicator({ if (celebrate) 1f else mark.progress(now) },Modifier.size(48.dp),
                                                color=mint,trackColor=mint.copy(.16f),strokeWidth=4.dp)
                                            Icon(Icons.Rounded.Eco,null,Modifier.size(24.dp),tint=colors.primary)
                                        }
                                    }
                                    if (snap.estimatesEnabled) Row {
                                        Metric("少吸约",compact(overview.cigarettesAvoided),"支",Icons.Rounded.SmokeFree,colors.primary) { dialog="estimate" }
                                        Metric("省下约",compact(overview.moneySaved.toLong()),"元",Icons.Rounded.MonetizationOn,Color(0xffce8b16)) { open("goals") }
                                    }
                                } else if (elapsed<1200 && !snap.estimatesEnabled && overview.totalDays==0 && overview.resistedCount==0 && awards.isEmpty()) {
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable {dialog="target"}.padding(vertical=4.dp),
                                        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                        Box(Modifier.size(40.dp).background(colors.primaryContainer,CircleShape),Alignment.Center) {
                                            Icon(Icons.Rounded.Eco,null,Modifier.size(22.dp),tint=colors.primary)
                                        }
                                        Column(Modifier.weight(1f)) {
                                            Text("先走完这 20 分钟",fontWeight=FontWeight.SemiBold)
                                            Caption("再过 ${duration((target-elapsed).coerceAtLeast(0))} 点亮「第一步」")
                                        }
                                        Icon(Icons.Rounded.ChevronRight,null,tint=muted)
                                    }
                                } else Row {
                                    if (snap.estimatesEnabled) {
                                        Metric("少吸约",compact(overview.cigarettesAvoided),"支",Icons.Rounded.SmokeFree,colors.primary) { dialog="estimate" }
                                        Metric("省下约",compact(overview.moneySaved.toLong()),"元",Icons.Rounded.MonetizationOn,Color(0xffce8b16)) { open("goals") }
                                    } else {
                                        Metric("无烟打卡",overview.totalDays.toString(),"天",Icons.Rounded.Eco,colors.primary) { open("journey") }
                                        Metric("连续打卡",overview.currentStreak.toString(),"天",Icons.Rounded.EmojiEvents,Color(0xffbc7517)) { open("journey") }
                                    }
                                    Metric("挺过烟瘾",overview.resistedCount.toString(),"次",Icons.Rounded.VerifiedUser,Color(0xff528fde)) { open("stats") }
                                }
                                HorizontalDivider(color = colors.outlineVariant)
                                Row(Modifier.height(IntrinsicSize.Min),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Mini(if (large) "徽章馆" else if (compact) "徽章 ${awards.size}/60" else "徽章馆 · ${awards.size}/60",awards.firstOrNull()?.def?.title ?: "下一枚 · 第一步",true,{ open("badges") }) {
                                        Medal(awards.firstOrNull() ?: snap.badges.first(),32)
                                    }
                                    Mini("健康恢复",phase?.category?.let { if (large) it else "$it · 参考" } ?: "约 20 分钟起",false,{open("health_map")}) {
                                        Box(Modifier.size(32.dp).background(mint,CircleShape),Alignment.Center) {
                                            Icon(Icons.Rounded.FavoriteBorder,null,Modifier.size(19.dp),tint = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                        val checkIn: @Composable () -> Unit = {
                            Panel(padding = if (compact) 10.dp else 14.dp, gap = if (compact) 6.dp else 10.dp) {
                                Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) { Heading(when {today == null -> if (quiet) "随手记" else "今天抽烟了吗？";today.smoked -> "今天记了 ${today.count} 支";else -> "今天无烟，已记下"}) }
                                    if (!large) Text("查看日历 ›",Modifier.clip(CircleShape).clickable { open("footprints") }.padding(vertical=5.dp,horizontal=4.dp),fontSize = 14.sp,color = colors.primary)
                                }
                                if (!quiet && showWeek && !firstDay) Week(vm, open)
                                if (today == null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Action(if (quiet) "今天无烟" else "✓  没抽",Modifier.weight(1.35f)) {
                                            vm.finishDay(vm.repository.recordDay(date.toString(),0,expected = null)) {
                                                "已记下 · 无烟打卡 ${it.overview.totalDays} 天"
                                            }
                                        }
                                        Action(if (quiet) "记录支数" else "抽了",Modifier.weight(1f),false) { dialog="edit" }
                                    }
                                } else Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(when {
                                        today.smoked -> "之前的进步还在"
                                        overview.currentStreak > 1 -> "最长连续打卡 ${overview.longestStreak} 天"
                                        else -> "无烟打卡 ${overview.totalDays} 天"
                                    },Modifier.weight(1f),color = colors.primary,fontWeight = FontWeight.Medium)
                                    Action("修改今天",main = false) { dialog="edit" }
                                }
                            }
                        }
                        if (!quiet && (compact || large)) {
                            checkIn()
                            summary()
                        } else {
                            summary()
                            checkIn()
                        }
                    }
                }
            }
            Box(Modifier.padding(horizontal = if (compact) 12.dp else 16.dp).padding(bottom = 12.dp)) {
                if (quiet && resume == null) {
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        Action("我的感受",Modifier.weight(1f),false) { open("feelings") }
                        Action("想抽了，缓一缓",Modifier.weight(1.4f),false) { open("craving") }
                    }
                } else HelpButton(resume?.let { "继续缓冲  " + clock(it.remaining(android.os.SystemClock.elapsedRealtime()).toLong()).takeLast(5) } ?: "烟瘾来了") { open("craving") }
            }
        }
        if (scroll.value > 0) Box(Modifier.fillMaxWidth().height(inset).background(colors.background.copy(.94f)))
    }
    when (dialog) {
        "edit" -> if (!planned) CountSheet(vm, date.toString(),false, { dialog="" })
        "estimate" -> Sheet("少吸与节省估算",{ dialog="" }) {
            if (snap.estimatesEnabled) {
                Heading("约 ${overview.cigarettesAvoided} 支 · ¥%.2f".format(Locale.CHINA,overview.moneySaved))
                Caption("每天 ${snap.dailyCigarettes} 支，每包 ${snap.cigarettesPerPack} 支，每包 ¥${snap.pricePerPack}。按经过的时间分段折算，再扣除已记录的支数。金额按未取整支数估算。")
            } else Caption("想知道少吸多少、能省多少钱？确认以前的习惯后就能估算，也可以一直只用计时。")
            Action(if (snap.estimatesEnabled) "修改基准" else "设置估算基准",Modifier.fillMaxWidth()) { dialog="";open("plan") }
        }
        "target" -> Sheet("下一站 · $goal",{dialog=""}) {
            if (next != null) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Medal(next, 40)
                Column {
                    Heading(next.def.title)
                    Caption(if (next.unlocked) "已收藏 · 这次也在靠近" else "达到目标，点亮这枚徽章")
                }
            }
            Caption("本次从 ${v3DateTime(overview.anchor)} 开始。漏记一天不会中断计时。")
            LinearProgressIndicator({ elapsed.toFloat()/target },Modifier.fillMaxWidth())
            Heading("还差 "+duration(target-elapsed))
            Action("查看徽章馆",Modifier.fillMaxWidth()) {dialog="";open("badges")}
        }
        "start" -> Sheet("现在出发？",{dialog=""}) {
            Caption("提前结束准备期，从现在开始计时。")
            Action("确认开始",Modifier.fillMaxWidth()) {
                vm.saveSettings(mapOf("quitDateTime" to vm.repository.nowSec())).onFailure { vm.notifyUser("出发时间未保存") }
                dialog=""
            }
        }
    }
}

@Composable private fun RowScope.Metric(label: String, value: String, unit: String, icon: ImageVector, tint: Color, click: () -> Unit) {
    Column(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(onClick = click),horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null,Modifier.size(16.dp),tint = tint)
            Text(" $label",fontSize = 13.sp,color = muted)
        }
        Row {
            Text(value,Modifier.alignByBaseline(),fontWeight = FontWeight.Bold,fontSize = if (unit.isEmpty() || value.length>4) 19.sp else 24.sp)
            Text(" $unit",Modifier.alignByBaseline(),fontSize = 13.sp)
        }
    }
}

@Composable private fun RowScope.Mini(title: String, value: String, gold: Boolean, click: () -> Unit, icon: @Composable () -> Unit) {
    Surface(click,Modifier.weight(1f).fillMaxHeight(), shape = RoundedCornerShape(14.dp),
        color = if (gold) colors.tertiaryContainer else colors.primaryContainer,
        contentColor = if (gold) colors.onTertiaryContainer else colors.onPrimaryContainer) {
        Row(Modifier.heightIn(min = 54.dp).padding(horizontal = 8.dp,vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),verticalAlignment = Alignment.CenterVertically) {
            icon()
            Column(Modifier.weight(1f)) {
                Text(title,fontSize = 13.sp,lineHeight = 18.sp,fontWeight = FontWeight.SemiBold)
                Text(value,fontSize = 12.sp,lineHeight = 17.sp,maxLines = 2,overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable fun Week(vm: AppViewModel, open: (String) -> Unit, week: CoastWeek = rememberWeek(vm)) {
    val today = vm.repository.today(vm.now)
    Row(Modifier.fillMaxWidth()) {
        week.days.forEach { entry ->
            val day = entry.date
            val current = day == today
            val smoked = (entry.count ?: 0) > 0
            val text = when { !entry.inPlan -> "计划开始前"; entry.count == null -> "未记"; smoked -> "${entry.count} 支"; else -> "无烟" }
            Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable(enabled = entry.inPlan) {
                vm.selectedDate = day.toString(); open("footprints")
            }.semantics { contentDescription = "$day $text" },horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (current) "今天" else "周"+"一二三四五六日"[day.dayOfWeek.value-1],fontSize = 12.sp,color = muted)
                val tint = if (smoked) colors.secondary else colors.primary
                Box(Modifier.padding(top = 3.dp).size(28.dp).background(
                    when { smoked -> colors.secondaryContainer;!entry.inPlan -> Color.Transparent;entry.count != null -> colors.primaryContainer;else -> colors.surfaceVariant },CircleShape)
                    .then(if (current) Modifier.border(1.dp,tint,CircleShape) else Modifier),Alignment.Center) {
                    if (entry.count != null && !smoked) Icon(Icons.Rounded.Check,null,Modifier.size(18.dp),tint = tint)
                    else Text(if (!entry.inPlan) "–" else if (smoked) entry.count.toString() else if (current) "今" else "·",fontSize = 12.sp,color = tint)
                }
            }
        }
    }
}

@Composable fun rememberWeek(vm: AppViewModel): CoastWeek {
    val today = vm.repository.today(vm.now)
    return remember(today, vm.dataRevision) { vm.repository.coastWeek(today) }
}
