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

import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.ui.viewinterop.AndroidView
import com.quitsmook.app.widget.WidgetUpdater
import com.quitsmook.app.widget.WidgetConfigStore
import com.quitsmook.app.ui.components.SegmentedControl

@Composable fun Widgets(vm:AppViewModel,back:()->Unit) {
    val ctx=LocalContext.current
    val snap=vm.snapshot
    val labels=listOf("专注计时","无烟概览","快捷行动","心愿进度","烟瘾回顾","徽章收藏","健康恢复")
    val modes=listOf("system","light","dark")
    val theme=snap["widgetTheme"].ifBlank {"system"}
    val privacy=snap["widgetPrivacy"]=="1"
    Page("桌面小组件",back) {
        Panel {
            Heading("新增组件的默认设置")
            SegmentedControl(listOf("跟随系统","浅色","深色"),modes.indexOf(theme).coerceAtLeast(0),
                { vm.saveSettings(mapOf("widgetTheme" to modes[it])) })
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("隐私模式",fontWeight=FontWeight.Bold)
                    Caption("隐藏金额、支数和具体内容")
                }
                Switch(privacy,{vm.saveSettings(mapOf("widgetPrivacy" to if(it)"1" else "0"))})
            }
            Caption("点添加后在桌面确认。已添加的组件可长按单独设置。")
        }
        for (index in listOf(0,2,1,5,6,4,3)) {
            val provider=WidgetUpdater.providers[index]
            val small=index!=1 && index!=2
            val height=if(index==2) 78.dp else 164.dp
            val size=if(small)"2 × 2" else if(index==1)"4 × 2" else "4 × 1"
            @Composable fun add() {
                Text(labels[index],fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                Caption(size)
                TextButton({
                    if (!WidgetUpdater.requestPin(ctx,provider)) Toast.makeText(ctx,"请长按桌面空白区域，从小组件列表添加",Toast.LENGTH_LONG).show()
                }) {Text("＋ 添加")}
            }
            Panel(padding=12.dp) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    val views=remember(snap,provider,night) {WidgetUpdater.render(ctx,vm.repository,snap,-(index+1),provider)}
                    AndroidView(factory={FrameLayout(it)},modifier=Modifier.then(if (small)Modifier.widthIn(max=164.dp).weight(1.2f) else Modifier.fillMaxWidth()).height(height),
                        update={host->
                            if(host.tag !== views) {
                                host.removeAllViews()
                                val child=views.apply(ctx,host)
                                child.isClickable=false
                                child.findViewById<android.view.View>(R.id.widgetCheckin)?.isClickable=false
                                child.findViewById<android.view.View>(R.id.widgetBreath)?.isClickable=false
                                host.addView(child)
                                host.tag=views
                            }
                        })
                    if (small) Column(Modifier.weight(1f)){ add() }
                }
                if (!small) Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) { add() }
            }
        }
    }
}
