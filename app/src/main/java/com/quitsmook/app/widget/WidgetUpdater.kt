package com.quitsmook.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import com.quitsmook.app.MainActivity
import com.quitsmook.app.R
import com.quitsmook.app.data.AppSnapshot
import com.quitsmook.app.data.QuitRepository
import com.quitsmook.app.data.CoastContent
import com.quitsmook.app.data.nextTimeGoal
import com.quitsmook.app.data.recentBadges
import com.quitsmook.app.data.quietHome
import com.quitsmook.app.data.nextAnniversary
import android.util.TypedValue
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint

object WidgetUpdater {
    val providers = listOf(
        CompactWidgetProvider::class.java,
        SummaryWidgetProvider::class.java,
        QuickWidgetProvider::class.java,
        GrowthWidgetProvider::class.java,
        UrgeWidgetProvider::class.java,
        BadgeWidgetProvider::class.java,
        HealthWidgetProvider::class.java,
    )

    fun updateAll(context: Context, snapshot: AppSnapshot? = null) {
        val manager = AppWidgetManager.getInstance(context)
        val repo = QuitRepository(context)
        val snap = snapshot ?: repo.loadSnapshot(repo.nowSec())
        var placed = false
        providers.forEach { provider ->
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, provider)) }.getOrDefault(IntArray(0))
            ids.forEach { id ->
                placed = true
                runCatching {
                    manager.updateAppWidget(id, render(context, repo, snap, id, provider))
                }.onFailure { android.util.Log.e("QuitSmoke", "Widget render failed", it) }
            }
        }
        if (placed) WidgetRefreshScheduler.schedule(context, snap.overview.anchor)
    }

    /** Asks the launcher to pin a widget. Returns false if this launcher has no pin support. */
    fun requestPin(context: Context, provider: Class<*>): Boolean = runCatching {
        val manager = AppWidgetManager.getInstance(context)
        manager.requestPinAppWidget(ComponentName(context, provider), null, null)
    }.getOrDefault(false)

    private fun recordCode(id: Int, offset: Int): Int = id * 31 + offset

    private fun flags(): Int = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    private fun openIntent(context: Context, route: String, id: Int, offset: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.quitsmook.app.OPEN.$route.${id}.${offset}"
            putExtra("route", route)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(context, recordCode(id, offset), intent, flags())
    }

    private fun broadcast(context: Context, action: String, id: Int, offset: Int): PendingIntent {
        val intent = Intent(context, WidgetActionReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("quitsmook://widget/$id/$action/$offset")
        }
        return PendingIntent.getBroadcast(context, recordCode(id, offset), intent, flags())
    }

    fun render(context: Context, repo: QuitRepository, snap: AppSnapshot, id: Int, provider: Class<*>,
               heightDp: Int = AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
                   .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,150)): RemoteViews {
        val o = snap.overview
        val now = repo.nowSec()
        val discreet = WidgetConfigStore.effectivePrivacy(context,id,snap)
        val light = WidgetConfigStore.isLight(context,id,snap)
        val ready = snap.ready
        val planned = o.start > now
        val active = ready && !planned
        val quiet = snap.quietHome(now)
        val card = if (light) R.drawable.coast_light else R.drawable.coast_dark
        val fg = if (light) 0xff103d50.toInt() else 0xfff1ffff.toInt()
        if (provider == QuickWidgetProvider::class.java) {
            val check = repo.getCheckin(repo.dateAt(now))
            return RemoteViews(context.packageName,R.layout.widget_quick).apply {
                setInt(R.id.widgetRoot,"setBackgroundResource",card)
                setInt(R.id.widgetCheckin,"setBackgroundResource",if (light) R.drawable.coast_white else R.drawable.coast_night)
                if (heightDp < 64) {
                    val pad=(4*context.resources.displayMetrics.density).toInt()
                    setViewPadding(R.id.widgetRoot,pad,pad,pad,pad)
                }
                setTextColor(R.id.widgetCheckin,fg)
                val undo = WidgetActionReceiver.pending()
                setTextViewText(R.id.widgetCheckin,when {
                    !active -> "查看计划"
                    check != null && undo != null -> "撤销打卡"
                    check != null -> "已记录  ›"
                    discreet -> "✓  打卡"
                    else -> "✓  今天没抽"
                })
                setTextViewText(R.id.widgetBreath,if(discreet || quiet) "缓一缓" else "烟瘾来了")
                setOnClickPendingIntent(R.id.widgetCheckin,when {
                    active && check == null -> broadcast(context,WidgetActionReceiver.ACTION_QUICK_CHECKIN,id,1)
                    active && check != null && undo != null -> broadcast(context,WidgetActionReceiver.ACTION_UNDO,id,2)
                    active -> openIntent(context,"edit_day",id,3)
                    else -> openIntent(context,"today",id,3)
                })
                setOnClickPendingIntent(R.id.widgetBreath, openIntent(context,"craving",id,4))
            }
        }
        val views = RemoteViews(context.packageName,R.layout.widget_coast)
        val short = heightDp < 130 || context.resources.configuration.fontScale >= 1.25f
        var route="today"
        var background=card
        var color=fg
        var title="QuitSmoke"
        var main="开始计划"
        var detail=""
        var size=if(short) 18f else 23f
        if (ready) when(provider) {
            CompactWidgetProvider::class.java, SummaryWidgetProvider::class.java -> {
                val wide=provider==SummaryWidgetProvider::class.java
                route=if(wide) "journey" else "today"
                background=when {
                    wide && light->R.drawable.sea_wide
                    wide->R.drawable.sea_wide_dark
                    light->R.drawable.sea_compact
                    else->R.drawable.sea_compact_dark
                }
                title=when { discreet->"专注时间";planned->"距离出发";else->"连续无烟" }
                val distance=kotlin.math.abs(now-o.anchor)
                val days=if (planned) (distance-1).coerceAtLeast(0)/86400 else distance/86400
                main=if(days>0) "$days 天" else ""
                if (wide) detail=when {
                    planned -> "查看出发计划"
                    !discreet && snap.estimatesEnabled -> "少吸约 ${o.cigarettesAvoided} 支    省下约 ¥${o.moneySaved.toLong()}"
                    discreet -> "查看进度"
                    quiet -> "下个纪念日 · ${nextAnniversary(o.anchor,now).label}"
                    else -> "无烟打卡 ${o.totalDays} 天"
                }
                views.apply {
                    setViewVisibility(R.id.coastTimer,View.VISIBLE)
                    setTextColor(R.id.coastTimer,color)
                    setTextViewTextSize(R.id.coastTimer,TypedValue.COMPLEX_UNIT_SP,if(short) 14f else if(wide || days==0L) 20f else 15f)
                    setChronometerCountDown(R.id.coastTimer,planned)
                    val remainder=(distance-days*86400)*1000
                    setChronometer(R.id.coastTimer,SystemClock.elapsedRealtime()+if (planned) remainder else -remainder,"%s",true)
                    if(wide) {
                        setInt(R.id.coastDetail,"setBackgroundResource",if(light)R.drawable.coast_white else R.drawable.coast_night)
                        val pad=((if(short) 2 else 6)*context.resources.displayMetrics.density).toInt()
                        setViewPadding(R.id.coastDetail,pad*2,pad,pad*2,pad)
                        if(short) {
                            title=if(days>0)"$title · $days 天" else title
                            main=""
                        }
                    }
                }
            }
            GrowthWidgetProvider::class.java -> {
                val goal=repo.getGoals(now).firstOrNull { !it.isDone }
                val elapsed=(now-o.anchor).coerceAtLeast(0)
                val next=snap.badges.nextTimeGoal(elapsed)
                val money=goal!=null && snap.estimatesEnabled
                val mark=nextAnniversary(o.anchor,now,annual=!quiet)
                val showMark=quiet || next==null
                val fraction=when {
                    money -> goal!!.progress
                    showMark -> mark.progress(now)
                    else -> elapsed.toFloat()/next!!.target
                }
                val percent=(fraction*100).toInt().coerceIn(0,if(money)100 else 99)
                title=if(discreet)"我的进度" else if(money)"心愿进度" else if(showMark)"下个纪念日" else "下一站"
                main="$percent%"
                detail=when {discreet -> "查看进度"; money && percent == 100 -> "已攒够 · 查看心愿"; money -> "约差 ¥${kotlin.math.ceil((goal!!.amount-goal.saved).coerceAtLeast(0.0)).toLong()}"; showMark -> mark.label;else -> next?.def?.description ?: "查看徽章"}
                views.setViewVisibility(R.id.coastProgress,View.VISIBLE)
                views.setProgressBar(R.id.coastProgress,100,percent,false)
                route=if(money)"goals" else if(showMark)"journey" else "badges"
            }
            UrgeWidgetProvider::class.java -> {
                val today=repo.today(now)
                val chart=repo.getWinsByDay(today)
                background=if(light)R.drawable.coast_radar else R.drawable.coast_dark
                color=0xffffffff.toInt()
                if (discreet || chart.sum()==0) {
                    title=if(discreet)"我的记录" else "近 7 天"
                    main=if(discreet)"查看回顾" else "暂无挺过记录"
                    size=if(short)14f else 16f
                    route="stats"
                } else {
                title="近 7 天挺过"
                main="${chart.sum()} 次"
                route="stats"
                val bitmap=Bitmap.createBitmap(280,68,Bitmap.Config.ARGB_8888)
                val paint=Paint(Paint.ANTI_ALIAS_FLAG)
                val canvas=Canvas(bitmap)
                chart.forEachIndexed { i,n ->
                    val h=(65f*n/(chart.maxOrNull() ?: 1).coerceAtLeast(1)).coerceAtLeast(5f)
                    paint.color=if(n>0)0xff71e2c5.toInt() else 0x5084e8d2
                    canvas.drawRoundRect(40f*i,67f-h,40f*i+26,67f,6f,6f,paint)
                }
                views.setViewVisibility(R.id.coastBars,View.VISIBLE)
                views.setImageViewBitmap(R.id.coastBars,bitmap)
                views.setContentDescription(R.id.coastBars,chart.mapIndexed { index, value ->
                    val day=today.minusDays((6-index).toLong())
                    "${day.monthValue}月${day.dayOfMonth}日 $value 次"
                }.joinToString("，"))
                }
            }
            BadgeWidgetProvider::class.java -> {
                route="badges"
                views.setViewVisibility(R.id.coastArt, View.VISIBLE)
                views.setImageViewResource(R.id.coastArt, R.drawable.coast_seal)
                val earned=snap.badges.filter {it.unlocked}
                title=if(discreet)"我的收藏" else "✦  我的徽章"
                background=if(light)R.drawable.coast_gold else card
                main="${earned.size} / ${snap.badges.size}"
                detail=if(discreet)"查看进度" else earned.minWithOrNull(recentBadges)?.def?.title ?: "下一枚 · 第一步"
            }
            HealthWidgetProvider::class.java -> {
                route="health_map"
                views.setViewVisibility(R.id.coastArt, View.VISIBLE)
                views.setImageViewResource(R.id.coastArt, R.drawable.coast_pulse)
                val item=CoastContent.get(context).phase(now-o.anchor)
                title=if(discreet)"今日一读" else "♡  健康恢复"
                main=if(discreet)"查看资料" else item?.title ?: "了解起步阶段"
                detail=if(discreet)"查看内容" else "${item?.category ?: "约 20 分钟"} · 群体参考"
                size=if(short)14f else 16f
            }
        }
        return views.apply {
            if (short) {
                val pad = (8 * context.resources.displayMetrics.density).toInt()
                setViewPadding(R.id.coastBody,pad,pad,pad,pad)
                setTextViewTextSize(R.id.coastLabel,TypedValue.COMPLEX_UNIT_SP,12f)
                setTextViewTextSize(R.id.coastDetail,TypedValue.COMPLEX_UNIT_SP,11f)
                setInt(R.id.coastDetail,"setMaxLines",1)
                if (provider==HealthWidgetProvider::class.java && !discreet) detail="群体参考"
            }
            setInt(R.id.widgetRoot,"setBackgroundResource",background)
            setTextColor(R.id.coastLabel,color)
            setTextColor(R.id.coastMain,color)
            setTextColor(R.id.coastDetail,color)
            setTextViewText(R.id.coastLabel,title)
            setTextViewText(R.id.coastMain,main)
            setTextViewTextSize(R.id.coastMain,TypedValue.COMPLEX_UNIT_SP,size)
            setViewVisibility(R.id.coastMain,if(main.isEmpty())View.GONE else View.VISIBLE)
            setTextViewText(R.id.coastDetail,detail)
            setViewVisibility(R.id.coastDetail,if(detail.isEmpty())View.GONE else View.VISIBLE)
            setOnClickPendingIntent(R.id.widgetRoot,openIntent(context,route,id,0))
        }
    }
}
