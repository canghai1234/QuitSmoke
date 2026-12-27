package com.quitsmook.app.ui.coast

import androidx.compose.foundation.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import com.quitsmook.app.ui.v3.v3DateTime
import com.quitsmook.app.ui.util.showTimePicker
import java.time.*
import java.util.Locale

import com.quitsmook.app.ui.components.SegmentedControl

@Composable fun Medal(b:BadgeStatus, size:Int=58) {
    val kind=b.def.key
    val (icon,tone)=when(kind) {
        "resistedCount" -> Icons.Rounded.VerifiedUser to 0xff14857b
        "longestStreak" -> Icons.Rounded.CalendarMonth to 0xff5681c3
        "moneySaved" -> Icons.Rounded.MonetizationOn to 0xffce861d
        "cigarettesAvoided" -> Icons.Rounded.Eco to 0xff38925f
        "breathSeconds" -> Icons.Rounded.Air to 0xff6373bb
        "elapsed" -> when(b.def.threshold) {
            1200L -> Icons.Rounded.Flag to 0xff17867f
            3600L -> Icons.Rounded.Eco to 0xff429558
            21600L -> Icons.Rounded.Air to 0xff568bc2
            43200L -> Icons.Rounded.DarkMode to 0xff7862bc
            86400L -> Icons.Rounded.WbSunny to 0xffda9024
            172800L -> Icons.Rounded.FavoriteBorder to 0xffdc7550
            259200L -> Icons.Rounded.AutoAwesome to 0xff2486af
            432000L -> Icons.Rounded.Shield to 0xff588251
            2592000L -> Icons.Rounded.CalendarMonth to 0xff277e86
            5184000L -> Icons.Rounded.Sailing to 0xff3378b4
            7776000L -> Icons.Rounded.Landscape to 0xff438653
            8640000L -> Icons.Rounded.EmojiEvents to 0xffbc741e
            15552000L -> Icons.Rounded.WbSunny to 0xffc66842
            23328000L -> Icons.Rounded.StarBorder to 0xff7d60b7
            31536000L -> Icons.Rounded.MilitaryTech to 0xffae6639
            43200000L -> Icons.Rounded.Sailing to 0xff247f96
            -2L -> Icons.Rounded.AutoAwesome to 0xff7762af
            86400000L -> Icons.Rounded.Landscape to 0xff278369
            -3L -> Icons.Rounded.EmojiEvents to 0xffb66b22
            -5L -> Icons.Rounded.Eco to 0xff197868
            else -> when ((b.target/86400%5).toInt()) {
                1 -> Icons.Rounded.StarBorder to 0xff9465be
                2 -> Icons.Rounded.MilitaryTech to 0xffbb6747
                3 -> Icons.Rounded.Landscape to 0xff3886ae
                4 -> Icons.Rounded.Sailing to 0xff188a92
                else -> Icons.Rounded.EmojiEvents to 0xffb16a38
            }
        }
        else -> Icons.Rounded.AutoAwesome to 0xffab62a6
    }
    val base=if (b.unlocked) Color(tone) else colors.surfaceVariant
    val shape = RoundedCornerShape(if (b.target%7==0L) 28 else 50)
    val text = b.def.description.substringAfter(' ',"")
    Column(horizontalAlignment=Alignment.CenterHorizontally) {
        Box(Modifier.size(size.dp).background(Brush.linearGradient(listOf(base.copy(.55f),base,base)),shape)
            .padding(3.dp).border(1.dp,Color.White.copy(.5f),shape),Alignment.Center) {
            Icon(icon,null,Modifier.size((size*.51f).dp),tint = if (b.unlocked) Color.White else muted)
            if (b.unlocked) Icon(Icons.Rounded.AutoAwesome,null,Modifier.align(Alignment.TopEnd).offset(4.dp,(-4).dp).size((size*.28f).dp),tint=Color(0xffffc751))
        }
        if (size>42 && text.isNotBlank()) Text(text,Modifier.offset(y=(-6).dp).background(if(b.unlocked)Color(tone) else colors.surfaceVariant,RoundedCornerShape(6.dp))
            .padding(horizontal=7.dp,vertical=1.dp),fontSize=11.sp,lineHeight=15.sp,fontWeight=FontWeight.Bold,color=if (b.unlocked) Color.White else muted)
    }
}

@Composable private fun AwardGrid(items:List<BadgeStatus>,select:(BadgeStatus)->Unit) {
    val count=if(LocalDensity.current.fontScale>1.2f) 2 else 3
    items.chunked(count).forEach {line->
        Row {
            line.forEach { b ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable {select(b)}.padding(vertical=6.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Medal(b)
                    Text(b.def.title,textAlign=TextAlign.Center,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
                    Caption(if(b.unlocked)"已获得" else "${(100*b.progress).toInt()}%")
                }
            }
            repeat(count-line.size){Spacer(Modifier.weight(1f))}
        }
    }
}

@Composable fun Badges(vm:AppViewModel,back:()->Unit,open:(String)->Unit) {
    val badges=vm.snapshot.badges
    val owned=badges.filter {it.unlocked}.sortedWith(recentBadges)
    val next = badges.nextTimeGoal((vm.now-vm.snapshot.overview.anchor).coerceAtLeast(0))
    var filter by rememberSaveable {mutableStateOf("全部")}
    var id by rememberSaveable {mutableStateOf("")}
    val shown=when(filter) {
        "全部" -> badges
        "已获得" -> owned
        "快达成" -> badges.filterNot {it.unlocked}.sortedByDescending {it.progress}.take(6)
        else -> badges.filter {it.def.category==filter}
    }
    Page("徽章馆",back) {
        Row(Modifier.fillMaxWidth().clip(corners).background(Brush.linearGradient(
            listOf(Color(0xff143950),Color(0xff08675f)))).padding(20.dp),
            verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(18.dp)) {
            Box(contentAlignment=Alignment.Center) {
                CircularProgressIndicator({owned.size.toFloat()/badges.size.coerceAtLeast(1)},Modifier.size(76.dp),
                    strokeWidth=5.dp,color=Color(0xffffd183),trackColor=Color.White.copy(.16f))
                Icon(Icons.Rounded.EmojiEvents,null,Modifier.size(38.dp),tint=Color(0xffffd183))
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                Caption("已获得 · 共 ${badges.size} 枚", Color(0xffade6df))
                Text("${owned.size} 枚",fontSize=28.sp,fontWeight=FontWeight.Bold,color=Color.White)
                if(next!=null) Caption("下一站 · ${next.def.description.substringAfter(' ')}", Color.White)
            }
        }
        val categories = badges.map { it.def.category }.distinct()
        val filters = listOf("全部","已获得","快达成","分类")
        var choose by rememberSaveable {mutableStateOf(false)}
        SegmentedControl(filters,
            filters.indexOf(filter).let {if(it<0) 3 else it}, { if(it==3) choose=true else filter=filters[it] })
        if (filter in categories) Caption("当前分类 · $filter")
        if(choose) Sheet("按类别查看",{choose=false}) {
            categories.forEach { category ->
                val all = badges.filter { it.def.category==category }
                Row(Modifier.fillMaxWidth().clickable {filter=category;choose=false}.heightIn(min=50.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                    Medal(all.firstOrNull {it.unlocked} ?: all.first(),34)
                    Text(category,Modifier.weight(1f))
                    Caption("${all.count{it.unlocked}} / ${all.size}")
                }
            }
        }
        Panel {
            if(shown.isEmpty()) Caption("这里暂时没有徽章，可以看看其他分类。")
            AwardGrid(shown){id=it.def.id}
        }
        Caption("已获得的徽章会保留。撤销刚才的记录时，对应的新徽章也会撤回。")
    }
    badges.find { it.def.id==id }?.let { b ->
        Sheet(b.def.title,{id=""}) {
            Box(Modifier.fillMaxWidth(),Alignment.Center){Medal(b,86)}
            Heading(b.def.description)
            LinearProgressIndicator({b.progress},Modifier.fillMaxWidth())
            Caption(if(b.unlocked) "${b.unlockedAt} 获得" else when(b.def.key) {
                "elapsed" -> "本次还差 "+duration((b.target - (vm.now-vm.snapshot.overview.anchor).coerceAtLeast(0)).coerceAtLeast(0))
                "breathSeconds" -> "已练习 ${b.actual.toInt()} 秒"
                else -> "当前进度 ${b.actual.toInt()} / ${b.target}"
            })
            val route=when(b.def.key) {
                "reason","moneySaved","cigarettesAvoided"->"plan"
                "reward"->"goals"
                "breathSeconds"->"craving"
                else->null
            }
            if(route!=null && !b.unlocked) Action(when(route){"plan"->"查看计划";"goals"->"我的心愿";else->"进入缓冲"},Modifier.fillMaxWidth()) {id="";open(route)}
        }
    }
}

@Composable fun Journey(vm:AppViewModel,open:(String)->Unit) {
    val snapshot=vm.snapshot
    val quiet=snapshot.quietHome(vm.now)
    val recent=rememberWeek(vm)
    val scene=remember(vm.dataRevision,quiet) {
        if (quiet) return@remember null
        val begin=vm.repository.midnight(vm.repository.today().minusDays(6))
        vm.repository.getCravings().filter {it.ts>=begin}.mapNotNull {it.mainScene}.groupingBy {it}.eachCount().filterValues{it>=3}.maxByOrNull{it.value}
    }
    val badges=snapshot.badges.sortedWith(recentBadges).take(3)
    Page("经历",action={IconButton({open("footprints")}){Icon(Icons.Rounded.CalendarMonth,"全部记录")}}) {
        Panel(padding=0.dp,gap=0.dp) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart=22.dp,topEnd=22.dp))
                .background(Color(0xff123a4a))) {
                Image(painterResource(R.drawable.sea_wide_dark),null,Modifier.matchParentSize(),contentScale=ContentScale.Crop)
                Column(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xe00a3442),Color.Transparent)))
                    .padding(20.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Caption(if (quiet) "连续无烟" else "无烟打卡", Color(0xffb9eee0))
                    Text("${if(quiet) (vm.now-snapshot.overview.anchor)/86400 else snapshot.overview.totalDays} 天",fontSize=36.sp,lineHeight=44.sp,fontWeight=FontWeight.Bold,color=Color.White)
                    Text(if (quiet) "从 ${vm.repository.dateAt(snapshot.overview.anchor)} 开始" else "连续无烟打卡 ${snapshot.overview.currentStreak} 天  ·  最长 ${snapshot.overview.longestStreak} 天",fontSize=13.sp,color=Color.White)
                }
            }
            Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                if (quiet) {
                    val mark=nextAnniversary(snapshot.overview.anchor,vm.now)
                    val year=nextAnniversary(snapshot.overview.anchor,vm.now,annual=true)
                    Heading("下个纪念日 · ${mark.label}")
                    LinearProgressIndicator({mark.progress(vm.now)}, Modifier.fillMaxWidth())
                    Caption("${mark.date}  ·  ${v3DateTime(mark.at).takeLast(5)}")
                    if (mark.at != year.at) Caption("${year.label}  ·  ${year.date}")
                } else {
                    Week(vm,open,recent)
                    Caption(if(recent.active==0) "计划开始后，可以在这里回看每天的记录。"
                        else "${if(recent.active==1) "今天" else "近 ${recent.active} 天"}   ·   无烟 ${recent.clear} 天   ·   抽过 ${recent.smoked} 天   ·   未记 ${recent.unmarked} 天")
                }
            }
        }
        if (quiet) Panel {
            MenuLine(Icons.Rounded.FavoriteBorder,"我的感受","回看日常里的变化，想写时再记"){open("feelings")}
            MenuLine(Icons.Rounded.CalendarMonth,if(snapshot.overview.totalDays==0)"打卡日历" else "无烟打卡 ${snapshot.overview.totalDays} 天","只统计实际打卡的日子，漏记不影响计时"){open("footprints")}
            if (snapshot.overview.totalCravings > 0) MenuLine(Icons.Rounded.Shield,"烟瘾记录","查看过往记录和场景"){open("stats")}
        } else Panel {
            MenuLine(Icons.Rounded.Shield,if(recent.wins>0) "近 7 天挺过 ${recent.wins} 次" else "烟瘾记录","查看烟瘾分布"){open("stats")}
            if (recent.wins > 0) {
                val peak = recent.days.maxOf { it.wins }.coerceAtLeast(1)
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.Bottom) {
                    recent.days.forEachIndexed { index,day ->
                        val label = if (index==6) "今天" else "${day.date.monthValue}/${day.date.dayOfMonth}"
                        Column(Modifier.weight(1f).clearAndSetSemantics {contentDescription="${day.date} 挺过 ${day.wins} 次"},
                            horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            if(day.wins>0) Caption(day.wins.toString(),colors.primary)
                            Box(Modifier.width(18.dp).height((3 + 42f*day.wins/peak).dp).background(
                                when {day.wins==0->colors.outlineVariant;index==6->mint;else->Color(0xff65bfae)},CircleShape))
                            Text(label,fontSize=11.sp,color=muted)
                        }
                    }
                }
            }
            if (scene != null || recent.wins > 0) Caption(if(scene!=null)"「${scene.key}」出现了 ${scene.value} 次。下次可以提前想好换个地方，给自己留几分钟。"
                else "挺过一次后，可以点「补场景」。同一场景记满 3 次就能看到规律。")
        }
        Panel {
            MenuLine(Icons.Rounded.MilitaryTech,"我的徽章","已获得 ${snapshot.badges.count{it.unlocked}} 枚"){open("badges")}
            var selected by rememberSaveable {mutableStateOf("")}
            AwardGrid(badges){selected=it.def.id}
            badges.find {it.def.id==selected}?.let { b ->
                Sheet(b.def.title,{selected=""}) {
                    Box(Modifier.fillMaxWidth(),Alignment.Center) {Medal(b,86)}
                    Heading(b.def.description)
                    Caption(if(b.unlocked) "${b.unlockedAt} 获得" else "当前进度 ${(b.progress*100).toInt()}%")
                    Action("查看全部徽章",Modifier.fillMaxWidth()) {selected="";open("badges")}
                }
            }
        }
        Panel {
            MenuLine(Icons.Rounded.FavoriteBorder,"健康恢复","时间线、长期获益与个人感受"){open("health_map")}
            MenuLine(Icons.Rounded.Flag,"我的心愿",if(snapshot.estimatesEnabled)"看看省下的钱能做什么" else "确认估算基准后查看进度"){open(if(snapshot.estimatesEnabled)"goals" else "plan")}
        }
    }
}

@Composable fun Me(vm:AppViewModel,open:(String)->Unit) {
    val s=vm.snapshot
    val modes=listOf("system","light","dark")
    var confirm by rememberSaveable {mutableStateOf(false)}
    Page("我的") {
        Panel {
            MenuLine(Icons.Rounded.Flag,"无烟计划","第 ${s.overview.totalSessions} 次尝试 · "+if(vm.now<s.overview.start)"准备中" else duration(vm.now-s.overview.start)){open("plan")}
        }
        Panel {
            Heading("首页节奏")
            val rhythms=listOf("auto","support","quiet")
            val selected=rhythms.indexOf(s["homeRhythm"]).coerceAtLeast(0)
            SegmentedControl(listOf("自动","陪伴","清简"),selected,{
                vm.putExtra("homeRhythm",rhythms[it]).onFailure { vm.notifyUser("设置未保存") }
            })
            Caption(when(selected) {
                1 -> "突出三分钟缓冲和每日打卡，随时能获得支持。"
                2 -> "计划开始后，优先显示纪念日和感受。仍可一键缓冲。"
                else -> "当前为${if(s.quietHome(vm.now)) "清简" else "陪伴"}。连续无烟满 30 天且近 14 天没有烟瘾记录时，自动切换到清简。"
            })
        }
        Caption("日常使用")
        Panel {
            MenuLine(Icons.Rounded.MonetizationOn,"少吸与节省估算",if (s.estimatesEnabled) "已开启 · 修改估算基准" else "可选 · 填写烟量和烟价后开启"){open("plan")}
            MenuLine(Icons.Rounded.Widgets,"桌面小组件","计时、快捷行动、徽章与健康等 7 种"){open("widgets")}
            MenuLine(Icons.Rounded.Fullscreen,"全屏计时"){open("display")}
            MenuLine(Icons.Rounded.NotificationsNone,"本地提醒",when { s["reminderEnabled"]!="1" -> "关闭"; s["eventsOnly"]=="1" -> "只提醒重要时刻 · "+s["reminderTime"]; else -> s["reminderTime"] }){open("reminder")}
            Heading("外观")
            SegmentedControl(listOf("跟随系统","浅色","深色"),modes.indexOf(s.themeMode).coerceAtLeast(0),{vm.saveSettings(mapOf("themeMode" to modes[it]))})
        }
        Caption("本机数据")
        Panel {
            MenuLine(Icons.Rounded.Lock,"备份与恢复","加密文件与本机快照"){open("backup")}
            MenuLine(Icons.Rounded.History,"全部记录与日记"){open("footprints")}
            MenuLine(Icons.Rounded.DeleteOutline,"清除全部应用记录"){confirm=true}
        }
        Caption("QuitSmoke ${com.quitsmook.app.BuildConfig.VERSION_NAME} · 无账号 · 无广告 · 纯离线\n健康资料供参考，待医学审校。")
    }
    if(confirm) AlertDialog(onDismissRequest={confirm=false}, title={Text("清除全部记录？")},
        text={Text("计划、打卡、日记、徽章、收藏和本地快照将被删除，提醒也会关闭。此操作无法撤销。")},
        confirmButton={TextButton({confirm=false;vm.resetAll()}){Text("确认清除",color=colors.error)}},
        dismissButton={TextButton({confirm=false}){Text("取消")}})
}
