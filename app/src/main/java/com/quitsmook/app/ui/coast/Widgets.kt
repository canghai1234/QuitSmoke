package com.quitsmook.app.ui.coast

import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.quitsmook.app.R
import com.quitsmook.app.data.AppSnapshot
import com.quitsmook.app.data.QuitRepository
import com.quitsmook.app.ui.AppViewModel
import com.quitsmook.app.ui.components.SegmentedControl
import com.quitsmook.app.widget.*

/** Both the gallery and the per-instance settings use the launcher's actual RemoteViews. */
@Composable
fun WidgetPreview(repo: QuitRepository, snap: AppSnapshot, provider: Class<*>, modifier: Modifier = Modifier, previewSize: DpSize? = null) {
    val ctx = LocalContext.current
    val quick = provider == QuickWidgetProvider::class.java
    val wide = quick || provider == SummaryWidgetProvider::class.java
    val aspect = previewSize?.let { it.width / it.height } ?: if (quick) 4.45f else if (wide) 2.1f else 1f
    val limit = previewSize?.let { minOf(it.width, 260.dp * aspect) } ?: if (wide) 390.dp else 184.dp
    BoxWithConstraints(modifier.widthIn(max = limit).fillMaxWidth().aspectRatio(aspect)) {
        val width = maxWidth.value.toInt()
        val height = maxHeight.value.toInt()
        val views = remember(snap, provider, night, width, height, LocalDensity.current.fontScale) {
            WidgetUpdater.render(ctx, repo, snap, -1 - WidgetUpdater.providers.indexOf(provider), provider, height, width)
        }
        AndroidView(factory = { FrameLayout(it) }, modifier = Modifier.fillMaxSize(), update = { host ->
            if (host.tag !== views) {
                host.removeAllViews()
                val child = views.apply(ctx, host)
                child.isClickable = false
                child.findViewById<View>(R.id.widgetCheckin)?.isClickable = false
                child.findViewById<View>(R.id.widgetBreath)?.isClickable = false
                host.addView(child)
                host.tag = views
            }
        })
    }
}

@Composable
fun Widgets(vm: AppViewModel, back: () -> Unit) {
    val ctx = LocalContext.current
    val snap = vm.snapshot
    val modes = listOf("system","light","dark")
    val privacy = snap["widgetPrivacy"] == "1"
    Page("桌面小组件",back) {
        Panel {
            Heading("新增组件的默认设置")
            SegmentedControl(listOf("跟随系统","浅色","深色"),modes.indexOf(snap["widgetTheme"]).coerceAtLeast(0), {
                vm.saveSettings(mapOf("widgetTheme" to modes[it])).onFailure { vm.notifyUser("外观未保存") }
            })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("隐私模式",fontWeight=FontWeight.Bold)
                    Caption("隐藏金额、支数和具体内容")
                }
                Switch(privacy, {
                    vm.saveSettings(mapOf("widgetPrivacy" to if(it) "1" else "0")).onFailure { vm.notifyUser("设置未保存") }
                })
            }
            Caption("添加后，可在桌面长按组件单独调整。")
        }

        @Composable fun entry(provider: Class<*>, modifier: Modifier = Modifier, horizontal: Boolean = false) {
            val wide = provider == SummaryWidgetProvider::class.java || provider == QuickWidgetProvider::class.java
            val grid = when { provider == QuickWidgetProvider::class.java -> "4 × 1"; wide -> "4 × 2"; else -> "2 × 2" }
            @Composable fun label() {
                Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(WidgetUpdater.name(provider),fontSize=15.sp,fontWeight=FontWeight.SemiBold)
                        Caption(grid)
                    }
                    FilledTonalIconButton(colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor=colors.primaryContainer,contentColor=colors.onPrimaryContainer
                    ), onClick = {
                        if (!WidgetUpdater.requestPin(ctx,provider)) Toast.makeText(ctx,"请长按桌面空白区域，从小组件列表添加",Toast.LENGTH_LONG).show()
                    }) { Icon(Icons.Rounded.Add, "添加" + WidgetUpdater.name(provider)) }
                }
            }
            Panel(modifier,padding=10.dp,gap=6.dp) {
                if (horizontal) Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    WidgetPreview(vm.repository,snap,provider,Modifier.weight(1f))
                    Box(Modifier.weight(1f)) { label() }
                } else {
                    WidgetPreview(vm.repository,snap,provider,Modifier.align(Alignment.CenterHorizontally))
                    label()
                }
            }
        }
        entry(SummaryWidgetProvider::class.java)
        entry(QuickWidgetProvider::class.java)
        val small = listOf(CompactWidgetProvider::class.java, BadgeWidgetProvider::class.java,
            GrowthWidgetProvider::class.java, HealthWidgetProvider::class.java)
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val pairs = maxWidth >= 324.dp && LocalDensity.current.fontScale <= 1.22f
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (pairs) small.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { entry(it,Modifier.weight(1f)) }
                    }
                } else small.forEach { entry(it,horizontal=true) }
                entry(UrgeWidgetProvider::class.java,horizontal=true)
            }
        }
    }
}
