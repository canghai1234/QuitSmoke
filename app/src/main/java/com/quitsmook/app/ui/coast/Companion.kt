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

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.quitsmook.app.ui.components.SegmentedControl

private val groups = listOf("全部","烟瘾与情绪","睡眠与精力","胃口与消化","其他变化","及时就医")
private val reactionGroup = listOf(1,1,1,1,1,2,2,3,3,2,2,2,3,4,4,4,4,4,3,4,5,5,5,5)
private const val caution = "群体参考 · 个人感受因人而异。不能代替检查和诊疗。"
private const val urgent = "突发持续胸痛、严重呼吸困难或较多咯血，请立即联系当地急救。痰中即使只有少量血丝也需尽快就医。"

@Composable fun Reader(vm: AppViewModel, first: Reading, close: () -> Unit, timer: String? = null, start: (() -> Unit)? = null, queue: List<Reading>? = null) {
    val data = vm.content
    var key by rememberSaveable(first.id) { mutableStateOf(first.id) }
    val item = data.entries[key] ?: first
    // Freeze the reading order when entering, even if a bookmark is removed.
    val ids = rememberSaveable(first.id) { ArrayList((queue ?: data.stories).map { it.id }) }
    val position = ids.indexOf(item.id)
    val article = item in data.stories
    val reaction = item in data.reactions
    val saved = item.id in vm.snapshot["coastFavorites"].split(',')
    var expanded by rememberSaveable(key) { mutableStateOf(false) }
    val seen = vm.snapshot["coastRead"].split(',').filter { it.isNotBlank() }
    LaunchedEffect(key) {
        if (article && key !in seen) vm.putExtra("coastRead",(seen+key).joinToString(","))
    }
    key(item.id) {
        Sheet(if (article) "短文 · ${item.category}" + if(position>=0) "   ${position+1}/${ids.size}" else "" else item.category,close) {
            Text(item.title,fontSize = 22.sp,fontWeight = FontWeight.Bold)
            item.sections.forEachIndexed { i,(heading,content) ->
                val highlighted = i == 0 && (article || reaction)
                Column(if (highlighted) Modifier.fillMaxWidth().background(if (article) colors.primaryContainer else colors.secondaryContainer,
                    RoundedCornerShape(16.dp)).padding(14.dp) else Modifier) {
                    if (heading.isNotEmpty()) Heading(heading)
                    Text(content,fontSize = 16.sp,lineHeight = 29.sp,color = colors.onSurface)
                }
            }
            if (item.references.isNotEmpty()) {
                Caption((if (reaction) "症状有多种可能原因，请勿自行诊断。" else caution) + " 内容待医学审校。")
                TextButton({ expanded=!expanded }) { Text(if (expanded) "收起资料来源" else "资料来源 · 离线可查") }
                if (expanded) androidx.compose.foundation.text.selection.SelectionContainer { Column(verticalArrangement=Arrangement.spacedBy(8.dp)) { item.references.forEach { Caption(it) } } }
            }
            if (reaction && position>=0 && item.related in data.entries)
                TextButton({key=item.related}) {Text("读一篇相关短文 ›")}
            if (timer != null) Action("返回缓冲 · "+if (timer=="00:00") "本轮已结束" else timer,Modifier.fillMaxWidth(),onClick=close)
            else if (article && start != null) Action("陪我三分钟",Modifier.fillMaxWidth()) {close();start()}
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton({vm.toggleFavorite(key)}) {
                    Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,null)
                    Text(if (saved) "已收藏" else "收藏")
                }
                if (position > 0) TextButton({key=ids[position-1]}) {Text("上一篇")}
                if (position >= 0 && position < ids.lastIndex) TextButton({key=ids[position+1]}) {Text("下一篇 ›")}
                else if (position<0 && item.related in data.entries) TextButton({key=item.related}) {Text("读一篇相关短文 ›")}
            }
        }
    }
}

@Composable fun Banner(label:String, title:String, icon:ImageVector, click:(()->Unit)? = null) {
    Row(Modifier.fillMaxWidth().clip(corners).background(Brush.linearGradient(listOf(Color(0xff11565a),Color(0xff147d80))))
        .then(if(click!=null) Modifier.clickable(onClick=click) else Modifier).padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Caption(label,Color(0xffbff3e5))
            Heading(title, Color.White)
        }
        Icon(icon,null,Modifier.size(32.dp),tint = Color.White)
    }
}

@Composable fun CompanionPage(vm:AppViewModel, open:(String)->Unit, initial:Int = 0, back:(()->Unit)? = null) {
    val data=vm.content
    var tab by rememberSaveable {mutableIntStateOf(initial)}
    var category by rememberSaveable { mutableStateOf("全部") }
    var query by rememberSaveable { mutableStateOf("") }
    var reading by rememberSaveable { mutableStateOf("") }
    val search=query.trim()
    val favorites=vm.snapshot["coastFavorites"].split(',')
    val read=vm.snapshot["coastRead"].split(',')
    val quiet=vm.snapshot.quietHome(vm.now)
    val day=vm.repository.today(vm.now).toEpochDay()
    val recommended=remember(vm.dataRevision,quiet,day) {
        if (quiet && !vm.snapshot.todaySmoked) data.dailyReading(day) else vm.recommendedReading()
    }
    val choices = if (tab==0) listOf("全部")+data.stories.map { it.category }.distinct().sortedByDescending { quiet && it=="无烟日常" } else groups
    val scope = remember(tab, category, favorites, quiet) {
        when (tab) {
            0 -> (if(quiet) data.stories.sortedByDescending { it in data.everyday } else data.stories).filter { category=="全部" || category==it.category }
            1 -> data.reactions.filterIndexed { i,_ -> category=="全部" || category==groups[reactionGroup[i]] }
            else -> favorites.reversed().mapNotNull { data.entries[it] }
        }
    }
    val list = remember(scope,search) { data.search(scope,search) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val state = androidx.compose.foundation.lazy.rememberLazyListState()
    var lastFilter by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(tab,category,search) {
        val filter = "$tab/$category/$search"
        if (filter != lastFilter) state.scrollToItem(0)
        lastFilter = filter
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.heightIn(min=58.dp),verticalAlignment = Alignment.CenterVertically) {
            if (back != null) IconButton(back) { Icon(Icons.Rounded.ArrowBack, "返回") }
            Text("陪伴",Modifier.weight(1f),fontSize = if (back == null) 26.sp else 20.sp,fontWeight = FontWeight.Bold)
            TextButton({open("craving")}) { Icon(Icons.Rounded.Air,null);Text(" 缓一缓") }
        }
        Caption("${data.stories.size} 篇短文 · ${data.reactions.size} 条反应速查 · 全部可离线阅读")
        Spacer(Modifier.height(12.dp))
        SegmentedControl(listOf("离线短文","反应速查","我的收藏"),tab, { focus.clearFocus();tab=it;query="";category="全部" })
        OutlinedTextField(query,{query=it.take(64)},Modifier.fillMaxWidth().padding(vertical=10.dp),
            placeholder={Text(when(tab) {0->"搜短文，如饭后、压力";1->"搜反应，如失眠、咳嗽";else->"在收藏中搜索"})},
            keyboardOptions=androidx.compose.foundation.text.KeyboardOptions(imeAction=androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions=androidx.compose.foundation.text.KeyboardActions(onSearch={focus.clearFocus()}),singleLine=true,shape=RoundedCornerShape(16.dp),
            leadingIcon={Icon(Icons.Rounded.Search,null)},trailingIcon={
                if (query.isNotEmpty()) IconButton({query=""}) { Icon(Icons.Rounded.Close,"清空搜索") }
            })
        LazyColumn(Modifier.weight(1f).imePadding(),state=state,verticalArrangement=Arrangement.spacedBy(6.dp),
            contentPadding=PaddingValues(bottom=20.dp)) {
            if (tab==1 || list.any { it in data.reactions.takeLast(4) }) {
                item { Surface(color=colors.secondaryContainer,shape=RoundedCornerShape(15.dp)) {
                    Caption(urgent,colors.onSecondaryContainer,Modifier.padding(12.dp))
                } }
            }
            if (tab<2) item {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    choices.forEach { value ->
                        FilterChip(category==value, {category=value}, label={ Text(value) },shape=CircleShape,
                            border=null, colors=FilterChipDefaults.filterChipColors(containerColor=colors.surface,
                                selectedContainerColor=mint,selectedLabelColor=Color.White))
                    }
                }
            }
            if (tab==0 && category=="全部" && search.isEmpty()) item {
                Banner("${if (quiet) "今日一读" else "此刻推荐"} · ${recommended.category}",recommended.title,Icons.Rounded.MenuBook) {reading=recommended.id}
            }
            item {
                if (list.isEmpty()) {
                    Panel {
                        Heading(if(tab==2 && favorites.none { it.isNotBlank() }) "还没有收藏" else "没有找到匹配的内容")
                        Caption(if (tab==2 && search.isEmpty()) "读到喜欢的内容，点一下收藏，就能在这里找到。"
                            else "试试更短的关键词，或切换到其他分类。")
                        if(search.isNotEmpty() || category!="全部") TextButton({query="";category="全部";focus.clearFocus()}) {Text("清除筛选")}
                    }
                } else Caption(when {
                    search.isNotEmpty() -> "找到 ${list.size} 条"
                    tab==0 -> "读过 ${list.count{it.id in read}} / ${list.size} 篇"
                    else -> "共 ${list.size} 条"
                })
            }
            items(list,key={it.id}) { item ->
                Surface(shape=RoundedCornerShape(16.dp),color=colors.surface) {
                    Box(Modifier.padding(horizontal=12.dp,vertical=3.dp)) {
                        MenuLine(if(item.id in favorites) Icons.Rounded.Bookmark else if(item in data.stories) Icons.Rounded.MenuBook else Icons.Rounded.FavoriteBorder,
                            item.title, item.category + if(item.id in read) " · 读过" else if(item in data.stories) " · 约 30 秒" else "") {focus.clearFocus();reading=item.id}
                    }
                }
            }
        }
    }
    data.entries[reading]?.let {Reader(vm,it,{reading=""},start={open("craving")},queue=list)}
}

@Composable fun Health(vm:AppViewModel, back:()->Unit, open:(String)->Unit, initialTab:Int=0) {
    val data=vm.content
    val phase=data.phase(vm.now-vm.snapshot.overview.anchor)
    val last=phase ?: data.timeline.first()
    var category by rememberSaveable {mutableStateOf("全部")}
    var tab by rememberSaveable {mutableIntStateOf(initialTab)}
    var detail by rememberSaveable {mutableStateOf("")}
    var editing by rememberSaveable {mutableStateOf(false)}
    val records=remember(vm.dataRevision){vm.repository.getHealthRecords(36500)}
    val today=vm.repository.today(vm.now).toString()
    val prev=records.firstOrNull { it.date==today }
    Page("健康恢复",back) {
        val next = data.timeline.firstOrNull { it.start > vm.now-vm.snapshot.overview.anchor }
        Column(Modifier.fillMaxWidth().clip(corners).background(Brush.linearGradient(
            listOf(Color(0xff0c4857),Color(0xff097364))))) {
            Row(Modifier.fillMaxWidth().clickable {detail=last.id}.padding(18.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Caption((if(phase==null) "首个参考阶段" else "当前参考阶段")+" · "+last.category,Color(0xffb1ebdc))
                    Heading(last.title,Color.White)
                }
                Icon(Icons.Rounded.FavoriteBorder,null,Modifier.size(30.dp),tint=Color.White)
            }
            if(next!=null && next!=last) {
                HorizontalDivider(Modifier.padding(horizontal=18.dp), color=Color.White.copy(.2f))
                Row(Modifier.fillMaxWidth().clickable {detail=next.id}.padding(horizontal=18.dp,vertical=12.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    Caption("下一阶段 · ${next.category}  ${next.title}",Color.White,Modifier.weight(1f))
                    Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint=Color.White)
                }
            }
        }
        Caption(caution+" 内容待医学审校。")
        SegmentedControl(listOf("时间线 16","专题 33","我的感受"),tab, {tab=it})
        when(tab) {
            0 -> {
                MenuLine(Icons.Rounded.Search,"戒烟后反应速查","搜索失眠、咳嗽等 24 条内容") {open("reactions")}
                Panel(gap=0.dp,padding=10.dp) {
                    data.timeline.forEach { m ->
                        val lit=phase!=null && m.start<=phase.start
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(14.dp)).background(if(m==phase) colors.primaryContainer else Color.Transparent).clickable {detail=m.id}.padding(horizontal=8.dp),
                            verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                            Box(Modifier.width(34.dp).fillMaxHeight(),Alignment.Center) {
                                Box(Modifier.width(2.dp).fillMaxHeight().padding(
                                    top=if(m==data.timeline.first()) 32.dp else 0.dp,
                                    bottom=if(m==data.timeline.last()) 32.dp else 0.dp)
                                    .background(if(lit) mint.copy(.45f) else colors.outlineVariant))
                                Box(Modifier.size(32.dp).background(if(lit) mint else colors.surfaceVariant,CircleShape),Alignment.Center) {
                                Icon(if (m==phase) Icons.Rounded.FavoriteBorder else if(lit) Icons.Rounded.Eco else Icons.Rounded.Flag,
                                    null,Modifier.size(19.dp),tint=if(lit) Color.White else muted)
                            }
                            }
                            Column(Modifier.weight(1f).padding(vertical=12.dp)) {
                                Caption(m.category+(if (m==phase) " · 当前参考" else ""),if(m==phase) colors.primary else muted)
                                Text(m.title,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                            }
                            Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint=muted)
                        }
                    }
                }

            }
            1 -> {
                ChoiceList(listOf("全部")+data.topics.map {it.category}.distinct(),category){category=it}
                Panel {data.topics.filter { category=="全部" || it.category==category }.forEach {
                    MenuLine(Icons.Rounded.Eco,it.title,it.category) {detail=it.id}
                }}
            }
            else -> {
                Action(if(prev==null) "记下今天的感受" else "修改今天的感受",Modifier.fillMaxWidth()){editing=true}
                if(records.isEmpty()) Caption("还没有记录。想写的时候，一句话就好。")
                records.forEach { r -> Panel {
                    Caption(r.date)
                    if(r.note.isNotBlank()) Text(r.note)
                    val scores=listOf("呼吸" to r.breathing,"睡眠" to r.sleep,"精力" to r.energy,"运动" to r.exercise,"咳嗽" to r.cough,"味觉" to r.taste)
                        .filter {it.second!=null}.joinToString("  "){"${it.first} ${it.second}"}
                    if(scores.isNotEmpty()) Caption(scores)
                } }
            }
        }
    }
    data.entries[detail]?.let {Reader(vm,it,{detail=""})}
    if(editing) {
        var error by rememberSaveable(today) { mutableStateOf("") }
        var text by rememberSaveable(today) {mutableStateOf(prev?.note.orEmpty())}
        Sheet("今天的感受",{editing=false}) {
            OutlinedTextField(text,{if(it.length<=500)text=it},Modifier.fillMaxWidth(),minLines=3,placeholder={Text("写一句就好")})
            Button({
                vm.saveHealthRecord(today,prev?.breathing,prev?.sleep,prev?.energy,prev?.exercise,prev?.cough,prev?.taste,text.trim())
                    .onSuccess {editing=false;vm.notifyUser("已保存在本机")}
                    .onFailure {error=it.message ?: "未能保存，请再试一次"}
            },Modifier.fillMaxWidth(),enabled=text.isNotBlank()) {Text("保存")}
            if(error.isNotEmpty()) Caption(error,colors.error)
        }
    }
}
