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

import com.quitsmook.app.ui.components.SegmentedControl

@Composable fun Medal(b:BadgeStatus, size:Int=58) {
    val kind=b.def.key
    val (icon,tone)=when(kind) {
        "resistedCount" -> Icons.Rounded.VerifiedUser to 0xff14857b
        "longestStreak" -> Icons.Rounded.CalendarMonth to 0xff5681c3
        "moneySaved" -> Icons.Rounded.MonetizationOn to 0xffce861d
        "cigarettesAvoided" -> Icons.Rounded.Eco to 0xff38925f
        "breathSeconds" -> Icons.Rounded.Air to 0xff6373bb
        "elapsed" -> when(b.target) {
            1200L -> Icons.Rounded.Flag to 0xff17867f
            3600L -> Icons.Rounded.Eco to 0xff429558
            21600L -> Icons.Rounded.Air to 0xff568bc2
            43200L -> Icons.Rounded.DarkMode to 0xff7862bc
            86400L -> Icons.Rounded.WbSunny to 0xffda9024
            172800L -> Icons.Rounded.FavoriteBorder to 0xffdc7550
            259200L -> Icons.Rounded.AutoAwesome to 0xff2486af
            432000L -> Icons.Rounded.Shield to 0xff588251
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
    val owned=badges.filter {it.unlocked}.sortedByDescending {it.earnedAt}
    var filter by rememberSaveable {mutableStateOf("全部")}
    var id by rememberSaveable {mutableStateOf("")}
    val shown=when(filter) {
        "全部" -> badges
        "已获得" -> owned
        "快达成" -> badges.filterNot {it.unlocked}.sortedByDescending {it.progress}.take(6)
        else -> badges.filter {it.def.category==filter}
    }
    Page("徽章馆",back) {
        Banner("已收藏的徽章","${owned.size} / ${badges.size}",Icons.Rounded.MilitaryTech)
        ChoiceList(listOf("全部","已获得","快达成")+badges.map{it.def.category}.distinct(),filter){filter=it}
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
    val recent=remember(vm.dataRevision){vm.repository.getStats(7,vm.now)}
    val scene=remember(vm.dataRevision) {
        val begin=vm.repository.midnight(vm.repository.today().minusDays(6))
        vm.repository.getCravings().filter {it.ts>=begin}.mapNotNull {it.mainScene}.groupingBy {it}.eachCount().filterValues{it>=3}.maxByOrNull{it.value}
    }
    val badges=snapshot.badges.sortedByDescending {it.earnedAt}.take(3)
    Page("经历",action={IconButton({open("footprints")}){Icon(Icons.Rounded.CalendarMonth,"全部记录")}}) {
        Panel {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.weight(1f)){Heading("累计无烟")}
                TextButton({open("footprints")}){Text("全部记录 ›")}
            }
            Text("${snapshot.overview.totalDays} 天",fontSize=38.sp,fontWeight=FontWeight.Bold,color=colors.primary)
            Week(vm,open)
            Caption("近 7 天 · 无烟 ${recent.good} 天，抽过 ${recent.smokedDays} 天，未记 ${recent.missing} 天")
        }
        Panel {
            MenuLine(Icons.Rounded.Shield,"近 7 天 · 挺过 ${recent.resistedCount} 次","查看烟瘾分布"){open("stats")}
            Caption(if(scene!=null)"「${scene.key}」出现了 ${scene.value} 次。下次可以提前想好换个地方，给自己留几分钟。"
                else "同一场景记录满 3 次后，这里会展示规律。")
        }
        Panel {
            MenuLine(Icons.Rounded.MilitaryTech,"我的徽章","已获得 ${snapshot.badges.count{it.unlocked}} 枚"){open("badges")}
            AwardGrid(badges){open("badges")}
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
        Caption("日常使用")
        Panel {
            MenuLine(Icons.Rounded.Widgets,"桌面小组件","计时、快捷行动、徽章与健康等 7 种"){open("widgets")}
            MenuLine(Icons.Rounded.Fullscreen,"全屏计时"){open("display")}
            MenuLine(Icons.Rounded.NotificationsNone,"本地提醒",if(s["reminderEnabled"]=="1")s["reminderTime"] else "关闭"){open("reminder")}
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
