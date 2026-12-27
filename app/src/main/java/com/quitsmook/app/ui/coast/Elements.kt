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

import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.*
import kotlinx.coroutines.delay

val ink = Color(0xff103d50)
val mint = Color(0xff008477)
val colors @Composable get() = MaterialTheme.colorScheme
val night @Composable get() = colors.background.luminance() < .35f
val muted @Composable get() = colors.onSurfaceVariant
val skyInk @Composable get() = if (night) Color.White else ink
val corners = RoundedCornerShape(22.dp)
fun clock(sec: Long) = String.format(Locale.US,"%02d:%02d:%02d",sec/3600%24,sec/60%60,sec%60)
fun duration(sec: Long) = (if (sec >= 86400) "${sec/86400} 天 " else "") + clock(sec)
fun compact(value: Long) = if (value >= 10000) String.format(Locale.CHINA, "%.1f万",value/10000.0) else value.toString()

@Composable fun Caption(text: String, color: Color = muted, modifier: Modifier = Modifier) =
    Text(text, modifier, color, fontSize = 13.sp, lineHeight = 19.sp)
@Composable fun Heading(text: String, color: Color = colors.onSurface) =
    Text(text, color = color, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 25.sp)

@Composable fun Panel(modifier: Modifier = Modifier, padding: Dp = 16.dp, gap: Dp = 10.dp, body: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = corners, color = colors.surface, border = BorderStroke(1.dp,colors.outlineVariant.copy(alpha=.42f))) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(gap), content = body)
    }
}

@Composable fun Action(label: String, modifier: Modifier = Modifier, main: Boolean = true, onClick: () -> Unit) {
    Surface(onClick, modifier.heightIn(min = 50.dp), shape = RoundedCornerShape(16.dp),
        color = if (main) mint else colors.surfaceVariant, contentColor = if (main) Color.White else colors.onSurface) {
        Box(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
            Text(label, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

@Composable fun MenuLine(icon: ImageVector, title: String, detail: String = "", onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
        .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(36.dp).background(colors.primaryContainer, RoundedCornerShape(12.dp)), Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = colors.primary)
        }
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (detail.isNotEmpty()) Caption(detail)
        }
        Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint = muted)
    }
}

@Composable fun Page(title: String, back: (() -> Unit)? = null, action: @Composable () -> Unit = {}, body: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().then(if (back != null) Modifier.navigationBarsPadding() else Modifier).imePadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 58.dp).padding(horizontal = if (back == null) 18.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            if (back != null) IconButton(back) { Icon(Icons.Rounded.ArrowBack, "返回") }
            Text(title,Modifier.weight(1f),fontWeight = FontWeight.Bold, fontSize = if (back == null) 26.sp else 20.sp)
            action()
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
            .padding(top = 4.dp,bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp), content = body)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun Sheet(title: String, close: () -> Unit, body: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface, dragHandle = null) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)
            .padding(top = 12.dp,bottom = 24.dp),verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Heading(title) }
                IconButton(close) { Icon(Icons.Rounded.Close, "关闭") }
            }
            body()
        }
    }
}

@Composable fun Scene(modifier: Modifier) {
    Box(modifier) {
        Image(painterResource(R.drawable.coast), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
        if (night) Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0xcc082238), Color(0x640c2241)))))
    }
}

@Composable fun HelpButton(label: String = "烟瘾来了", onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp))
        .background(Brush.horizontalGradient(listOf(Color(0xffff9856),Color(0xffff7950))))
        .clickable(onClick = onClick).padding(horizontal = 16.dp),verticalAlignment = Alignment.CenterVertically) {
        val dark = Color(0xff402018)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Rounded.Air,null,tint = dark)
        Spacer(Modifier.width(10.dp))
        Text(label,color = dark,fontSize = 18.sp,fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight,null,tint = dark,modifier = Modifier.size(18.dp))
    }
}

@Composable fun Feedback(vm: AppViewModel, modifier: Modifier, hideSaved: Boolean) {
    val badge = vm.badgeToast
    LaunchedEffect(badge) {
        if (badge != null) {
            if (vm.notice?.change == null) vm.notifyUser("新徽章 · ${badge.def.title}")
            vm.dismissBadgeToast()
        }
    }
    var sceneId by rememberSaveable { mutableStateOf<Long?>(null) }
    val notice = vm.notice
    if (notice != null) {
        val view = androidx.compose.ui.platform.LocalView.current
        var acknowledged by rememberSaveable { mutableLongStateOf(0L) }
        LaunchedEffect(notice) {
            if (notice.change != null && acknowledged != notice.ends &&
                notice.ends > android.os.SystemClock.elapsedRealtime() && vm.snapshot.pref("vibrationEnabled", "1") != "0") {
                acknowledged = notice.ends
                view.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            }
            delay((notice.ends - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0))
            if (vm.notice === notice) vm.notice = null
        }
        if (!hideSaved || notice.change==null) Surface(modifier.padding(horizontal=12.dp,vertical=3.dp).widthIn(max = 520.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            shape = RoundedCornerShape(18.dp), color = Color(0xff103b45),contentColor = Color.White, shadowElevation = 5.dp) {
            Row(Modifier.padding(start = 14.dp,end = 4.dp).heightIn(min = 52.dp),verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable(onClickLabel = "收起提示") { vm.notice = null }.padding(vertical = 6.dp)) {
                    Text(notice.text,fontSize = 14.sp,lineHeight = 20.sp,fontWeight = FontWeight.SemiBold)
                    notice.reward?.let { reward ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.MilitaryTech, null, Modifier.size(16.dp), tint = Color(0xffffd486))
                            Caption(" $reward", Color(0xffffd486))
                        }
                    }
                }
                notice.change?.let { change ->
                    change.craving?.let { id -> TextButton({ sceneId = id; vm.notice = null }) { Text("补场景", color = Color(0xff99fbe1)) } }
                    TextButton({
                        vm.notice = null
                        change.undo().onSuccess { vm.refresh(false); vm.notifyUser("已撤销，原有记录已恢复") }
                            .onFailure { vm.notifyUser(it.message ?: "请核对当天记录") }
                    }) { Text("撤销", color = Color(0xff99fbe1)) }
                }
                if (notice.change?.craving == null) IconButton({ vm.notice = null }) { Icon(Icons.Rounded.Close, "收起提示", Modifier.size(18.dp)) }
            }
        }
    }
    sceneId?.let { id ->
        Sheet("当时在做什么？", { sceneId = null }) {
            ChoiceList(listOf("饭后","压力","社交","咖啡","工作间隙","睡前","无聊","起床","开车","喝酒","其他"),"") {
                vm.repository.setScene(id,it).onSuccess { vm.refresh(); vm.notifyUser("已记下 · $it") }
                    .onFailure { vm.notifyUser("保存失败，请在记录中核对") }
                sceneId = null
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun ChoiceList(items: List<String>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        items.forEach { item ->
            FilterChip(item == selected,{ onSelect(item) }, label = { Text(item,fontSize = 13.sp) },
                shape = CircleShape, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = mint,selectedLabelColor = Color.White))
        }
    }
}
