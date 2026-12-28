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
import android.os.Build
import android.util.SizeF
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

    fun name(provider: Class<*>) = when (provider) {
        CompactWidgetProvider::class.java -> "专注计时"
        SummaryWidgetProvider::class.java -> "无烟概览"
        QuickWidgetProvider::class.java -> "快捷行动"
        GrowthWidgetProvider::class.java -> "心愿进度"
        UrgeWidgetProvider::class.java -> "烟瘾回顾"
        BadgeWidgetProvider::class.java -> "徽章收藏"
        HealthWidgetProvider::class.java -> "健康恢复"
        else -> "桌面小组件"
    }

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
                    manager.updateAppWidget(id, forLauncher(context, repo, snap, id, provider))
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

    private fun wide(provider: Class<*>) =
        provider == SummaryWidgetProvider::class.java || provider == QuickWidgetProvider::class.java

    // A launcher can report both orientations. Pair portrait width with portrait height,
    // instead of combining the smallest dimension from each orientation.
    private fun forLauncher(context: Context, repo: QuitRepository, snap: AppSnapshot, id: Int, provider: Class<*>): RemoteViews {
        val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(id)
        if (Build.VERSION.SDK_INT >= 31) {
            @Suppress("DEPRECATION")
            val sizes = options.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES)
                ?.distinct()?.filter { it.width > 0 && it.height > 0 }.orEmpty()
            if (sizes.size in 1..16) {
                val layouts = sizes.associateWith { render(context, repo, snap, id, provider, it.height.toInt(), it.width.toInt()) }
                return if (layouts.size == 1) layouts.values.first() else RemoteViews(layouts)
            }
        }
        val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it>0 } ?: if (wide(provider)) 280 else 120
        val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT).takeIf { it>0 } ?: if (provider == QuickWidgetProvider::class.java) 54 else 120
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH).coerceAtLeast(w)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).coerceAtLeast(h)
        val portrait = render(context, repo, snap, id, provider, maxH, w)
        return if (maxW == w && maxH == h) portrait
            else RemoteViews(render(context, repo, snap, id, provider, h, maxW), portrait)
    }

    fun render(context: Context, repo: QuitRepository, snap: AppSnapshot, id: Int, provider: Class<*>,
               heightDp: Int = if (provider == QuickWidgetProvider::class.java) 76 else 160,
               widthDp: Int = if (wide(provider)) 336 else 160): RemoteViews {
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
        // A tall launcher row must not inflate text into the illustration.
        val heightBudget = if (provider == SummaryWidgetProvider::class.java) minOf(heightDp, (widthDp / 1.78f).toInt()) else heightDp
        val type = WidgetTypography(context.resources, widthDp.coerceAtLeast(90), heightBudget.coerceAtLeast(46))
        if (provider == QuickWidgetProvider::class.java) {
            val check = repo.getCheckin(repo.dateAt(now))
            return RemoteViews(context.packageName,R.layout.widget_quick).apply {
                setInt(R.id.widgetRoot,"setBackgroundResource",card)
                setInt(R.id.widgetCheckin,"setBackgroundResource",if (light) R.drawable.coast_white else R.drawable.coast_night)
                val pad = type.px((heightDp/9).coerceIn(4,10))
                setViewPadding(R.id.widgetRoot,pad,pad,pad,pad)
                setTextColor(R.id.widgetCheckin,fg)
                val undo = WidgetActionReceiver.pending()
                val left = when {
                    !active -> "查看计划"
                    check != null && undo != null -> "撤销打卡"
                    check != null -> "已记录  ›"
                    discreet -> "✓  打卡"
                    else -> "✓  今天没抽"
                }
                val right = if (discreet || quiet) "缓一缓" else "烟瘾来了"
                val buttonWidth = (widthDp / 2 - heightDp.coerceAtMost(90)/9 - 18).coerceAtLeast(60)
                val preferred = (16 * context.resources.configuration.fontScale).coerceIn(14f, if (heightDp < 60) 16f else 19f)
                val font = minOf(type.fit(left,preferred,buttonWidth,true), type.fit(right,preferred,buttonWidth,true))
                type.run { size(R.id.widgetCheckin,font); size(R.id.widgetBreath,font) }
                setTextViewText(R.id.widgetCheckin,left)
                setTextViewText(R.id.widgetBreath,right)
                setOnClickPendingIntent(R.id.widgetCheckin,when {
                    active && check == null -> broadcast(context,WidgetActionReceiver.ACTION_QUICK_CHECKIN,id,1)
                    active && check != null && undo != null -> broadcast(context,WidgetActionReceiver.ACTION_UNDO,id,2)
                    active -> openIntent(context,"edit_day",id,3)
                    else -> openIntent(context,"today",id,3)
                })
                setOnClickPendingIntent(R.id.widgetBreath, openIntent(context,"craving",id,4))
            }
        }
        // Launchers can reapply actions to an existing view. Clear any conditional
        // content first, including the previous clock and chart in private mode.
        val views = RemoteViews(context.packageName,R.layout.widget_coast).apply {
            setViewVisibility(R.id.coastSpace,View.VISIBLE)
            setViewVisibility(R.id.coastVeil,View.GONE)
            setViewVisibility(R.id.coastArt,View.GONE)
            setViewVisibility(R.id.coastBars,View.GONE)
            setViewVisibility(R.id.coastProgress,View.GONE)
            setViewVisibility(R.id.coastTimer,View.GONE)
            setViewVisibility(R.id.coastInlineTimer,View.GONE)
        }
        var route = "today"
        var background = card
        var color = fg
        var secondary = if (light) 0xff436572.toInt() else 0xffb1d6d9.toInt()
        var title = "QuitSmoke"
        var main: CharSequence = "开始计划"
        var detail = ""
        var icon = 0
        var mainSize = type.headline
        var detailPadding = 0
        val pad = type.px(type.inset)
        if (ready) when(provider) {
            CompactWidgetProvider::class.java, SummaryWidgetProvider::class.java -> {
                val overview = provider == SummaryWidgetProvider::class.java
                val wide = widthDp >= 215 || overview
                route = if (overview) "journey" else "today"
                background = when {
                    wide && light -> R.drawable.sea_wide
                    wide -> R.drawable.sea_wide_dark
                    light -> R.drawable.sea_compact
                    else -> R.drawable.sea_compact_dark
                }
                title = when { discreet -> "专注时间"; planned -> "距离出发"; else -> "连续无烟" }
                val distance = kotlin.math.abs(now-o.anchor)
                val days = if (planned) (distance-1).coerceAtLeast(0)/86400 else distance/86400
                main = if (days>0) type.metric(days.toString()," 天",color,.48f) else ""
                secondary = if(light) 0xff245161.toInt() else 0xffdbf5fa.toInt()
                val inline = wide && days>0
                val timer = if (inline) R.id.coastInlineTimer else R.id.coastTimer
                // Reserve two hour digits even while the system chronometer shows mm:ss.
                val timerWidth = (type.available * (if (inline) .40 else if(wide) .68 else .86)).toInt()
                val timerSize = type.fit("88:88:88", when {
                    days==0L -> type.number * .9f
                    inline -> type.timer * 1.18f
                    else -> type.timer
                },timerWidth,true)
                val valueWidth = (type.available * (if (inline) .37f else .79f)).toInt()
                mainSize = type.fit(main, type.number * (if (inline) 1.12f else .93f),valueWidth,true)
                if (overview) detail = when {
                    discreet -> "查看进度  ›"
                    planned -> "查看出发计划  ›"
                    snap.estimatesEnabled -> "少吸约 ${amount(o.cigarettesAvoided)} 支   ·   省下约 ¥${amount(o.moneySaved.toLong())}"
                    quiet -> "下个纪念日 · ${nextAnniversary(o.anchor,now).label}"
                    else -> "无烟打卡 ${o.totalDays} 天"
                }
                views.apply {
                    setViewVisibility(R.id.coastSpace, View.GONE)
                    setViewVisibility(R.id.coastVeil, View.VISIBLE)
                    setImageViewResource(R.id.coastVeil,if(light) R.drawable.coast_veil else R.drawable.coast_veil_night)
                    setViewPadding(R.id.coastMetric,0,type.px(if(type.compact) 1 else 4),0,0)
                    setViewVisibility(timer,View.VISIBLE)
                    setTextColor(timer,color)
                    type.run { size(timer,timerSize) }
                    setChronometerCountDown(timer,planned)
                    val remainder = (distance-days*86400)*1000
                    setChronometer(timer,SystemClock.elapsedRealtime()+if (planned) remainder else -remainder,"%s",true)
                    if (overview) {
                        setInt(R.id.coastDetail,"setBackgroundResource",if(light)R.drawable.coast_white else R.drawable.coast_night)
                        detailPadding = if (type.compact) 8 else 12
                        val h = type.px(detailPadding)
                        val v = type.px(if(type.compact) 4 else 7)
                        setViewPadding(R.id.coastDetail,h,v,h,v)
                        setInt(R.id.coastDetail,"setGravity",android.view.Gravity.CENTER)
                    }
                }
            }
            GrowthWidgetProvider::class.java -> {
                val goal = repo.getGoals(now).firstOrNull { !it.isDone }
                val elapsed = (now-o.anchor).coerceAtLeast(0)
                val next = snap.badges.nextTimeGoal(elapsed)
                val money = goal != null && snap.estimatesEnabled
                val mark = nextAnniversary(o.anchor,now,annual=!quiet)
                val showMark = quiet || next==null
                val fraction = when {
                    money -> goal!!.progress
                    showMark -> mark.progress(now)
                    else -> elapsed.toFloat()/next!!.target
                }
                val percent = (fraction*100).toInt().coerceIn(0,if(money)100 else 99)
                title = when { discreet -> "我的进度"; money -> "心愿进度"; showMark -> "下个纪念日"; else -> "下一站" }
                main = type.metric(percent.toString()," %",secondary,.56f)
                mainSize = type.number
                icon = R.drawable.coast_flag
                detail = when {
                    discreet -> "查看进度"
                    money && percent==100 -> "已攒够 · 查看心愿"
                    money -> "还差约 ¥${amount(kotlin.math.ceil((goal!!.amount-goal.saved).coerceAtLeast(0.0)).toLong())}"
                    showMark -> mark.label
                    else -> next?.def?.description?.replace("无烟时间 ", "无烟 ") ?: "查看徽章"
                }
                views.setViewVisibility(R.id.coastProgress,View.VISIBLE)
                views.setProgressBar(R.id.coastProgress,100,percent,false)
                route = if(money) "goals" else if(showMark) "journey" else "badges"
            }
            UrgeWidgetProvider::class.java -> {
                val today = repo.today(now)
                val chart = repo.getWinsByDay(today)
                background = if(light) R.drawable.coast_radar else R.drawable.coast_dark
                color = 0xffffffff.toInt()
                secondary = 0xffb8e8e4.toInt()
                icon = R.drawable.coast_wave
                route = "stats"
                if (discreet || chart.sum()==0) {
                    title = if(discreet) "我的记录" else "近 7 天"
                    main = if(discreet) "查看回顾" else "暂无记录"
                } else {
                    title = "近 7 天挺过"
                    main = type.metric(chart.sum().toString()," 次",secondary)
                    mainSize = type.number
                    val bitmap = Bitmap.createBitmap(280,88,Bitmap.Config.ARGB_8888)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                    val canvas = Canvas(bitmap)
                    val peak = chart.maxOrNull()!!.coerceAtLeast(1)
                    chart.forEachIndexed { i,n ->
                        val h = (84f*n/peak).coerceAtLeast(6f)
                        paint.color = if(n>0) 0xff75e7cd.toInt() else 0x6884e8d2
                        canvas.drawRoundRect(41f*i,88f-h,41f*i+32,88f,8f,8f,paint)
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
                route = "badges"
                icon = R.drawable.coast_seal
                val earned = snap.badges.filter { it.unlocked }
                title = if(discreet) "我的收藏" else "我的徽章"
                background = if(light) R.drawable.coast_gold else card
                if (light) {
                    color = 0xff643812.toInt()
                    secondary = 0xff84511f.toInt()
                }
                main = type.metric(earned.size.toString()," / ${snap.badges.size}",secondary,.55f)
                mainSize = type.number
                detail = if (discreet) "查看进度" else earned.minWithOrNull(recentBadges)?.def?.title ?: "下一枚 · 第一步"
            }
            HealthWidgetProvider::class.java -> {
                route = "health_map"
                icon = R.drawable.coast_pulse
                val item = CoastContent.get(context).phase(now-o.anchor)
                title = if(discreet) "今日一读" else "健康恢复"
                val text = if(discreet) "查看资料" else item?.title ?: "了解起步阶段"
                main = type.healthTitle(text)
                val phase = item?.category ?: "约 20 分钟"
                detail = when {
                    discreet -> "离线阅读"
                    type.available >= 124 -> "$phase · 群体参考"
                    type.available >= 104 -> "${phase.replace(" ", "")} · 群体参考"
                    else -> "群体参考"
                }
            }
        }
        return views.apply {
            setInt(R.id.widgetRoot,"setBackgroundResource",background)
            setViewPadding(R.id.coastBody,pad,pad,pad,pad)
            if (icon!=0) {
                setViewVisibility(R.id.coastArt, View.VISIBLE)
                setImageViewResource(R.id.coastArt, icon)
            }
            setTextColor(R.id.coastLabel,secondary)
            setTextColor(R.id.coastMain,color)
            setTextColor(R.id.coastDetail,secondary)
            setTextViewText(R.id.coastLabel,title)
            setTextViewText(R.id.coastMain,main)
            setViewVisibility(R.id.coastMain,if(main.isEmpty()) View.GONE else View.VISIBLE)
            setTextViewText(R.id.coastDetail,detail)
            setViewVisibility(R.id.coastDetail,if(detail.isEmpty()) View.GONE else View.VISIBLE)
            val lines = if (provider==HealthWidgetProvider::class.java) 2 else 1
            setInt(R.id.coastMain,"setMaxLines",lines)
            type.run {
                size(R.id.coastLabel,fit(title,label,available - if(icon!=0) 24 else 0))
                size(R.id.coastMain,fit(main,mainSize,bold=true,lines=lines))
                size(R.id.coastDetail,fit(detail,caption,available-detailPadding*2))
            }
            setOnClickPendingIntent(R.id.widgetRoot,openIntent(context,route,id,0))
        }
    }

    private fun amount(value: Long) = if (value < 10000) value.toString()
        else "%.1f万".format(java.util.Locale.CHINA,value/10000.0)
}
