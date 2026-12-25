package com.quitsmook.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.view.View
import android.widget.RemoteViews
import com.quitsmook.app.MainActivity
import com.quitsmook.app.R
import com.quitsmook.app.data.AppSnapshot
import com.quitsmook.app.data.QuitRepository
import java.time.Instant
import java.time.ZoneId
import kotlin.math.max

object WidgetUpdater {
    private const val PREFS = "widget_state"

    fun updateAll(context: Context) {
        val snapshot = QuitRepository(context).loadSnapshot()
        updateAll(context, snapshot)
    }

    fun updateAll(context: Context, snapshot: AppSnapshot) {
        val manager = AppWidgetManager.getInstance(context)
        val providers = listOf(
            CompactWidgetProvider::class.java to R.layout.widget_compact,
            SummaryWidgetProvider::class.java to R.layout.widget_summary,
            QuickWidgetProvider::class.java to R.layout.widget_quick,
        )
        for ((provider, layout) in providers) {
            val ids = manager.getAppWidgetIds(ComponentName(context, provider))
            for (id in ids) {
                manager.updateAppWidget(id, build(context, snapshot, layout, id))
            }
        }
    }

    private fun build(context: Context, snapshot: AppSnapshot, layout: Int, widgetId: Int): RemoteViews {
        val views = RemoteViews(context.packageName, layout)
        val prefs = snapshot.prefs
        val now = System.currentTimeMillis() / 1000L
        val anchor = snapshot.overview.anchor
        val elapsed = if (snapshot.ready && anchor > 0) max(0L, now - anchor) else 0L
        val planned = anchor > now
        val privacy = prefs["widgetPrivacy"] == "1"
        val showMoney = prefs["widgetMoney"] != "0"
        val showCount = prefs["widgetCount"] != "0"
        val showButtons = prefs["widgetButtons"] != "0"
        val days = elapsed / 86400
        val hours = elapsed % 86400 / 3600
        val minutes = elapsed % 3600 / 60
        val seconds = elapsed % 60
        val time = when {
            planned -> ""
            days > 0 -> "$days 天"
            else -> "%02d:%02d:%02d".format(hours, minutes, seconds)
        }
        val dark = when (prefs["widgetTheme"]) {
            "dark" -> true
            "light" -> false
            else -> snapshot.themeMode == "dark" ||
                (snapshot.themeMode == "system" &&
                    context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
                    Configuration.UI_MODE_NIGHT_YES)
        }
        val background = if (dark) R.drawable.widget_bg_dark else R.drawable.widget_bg_light
        val foreground = Color.parseColor(if (dark) "#FFF4E4D7" else "#FF173D33")
        val muted = Color.parseColor(if (dark) "#FFB8CBC2" else "#FF617369")
        val accent = Color.parseColor(if (dark) "#FFF2A57C" else "#FFB85A37")
        views.setInt(R.id.widgetRoot, "setBackgroundResource", background)

        val headline = when {
            !snapshot.ready -> "把自由，慢慢找回来"
            planned -> {
                val remaining = anchor - now
                val d = remaining / 86400
                val h = remaining % 86400 / 3600
                val m = remaining % 3600 / 60
                if (d > 0) "准备期 · $d 天" else "准备期 · $h 小时 $m 分"
            }
            else -> if (privacy) "正在照顾自己" else time
        }
        val eyebrow = when {
            !snapshot.ready -> "清息 · 无烟生活"
            planned -> "无烟计划即将开始"
            privacy -> "清息 · 隐私模式"
            else -> "已戒烟"
        }
        val sub = when {
            !snapshot.ready -> "点一下，开启你的第一口深呼吸"
            planned -> "把水杯放在手边，想好第一次烟瘾来袭时要做的事"
            privacy -> "今天也照顾好自己"
            else -> {
                val money = snapshot.overview.moneySaved
                val count = snapshot.overview.cigarettesAvoided
                val parts = ArrayList<String>()
                if (showMoney) parts.add("已省 ¥${"%.2f".format(money)}")
                if (layout != R.layout.widget_compact && showCount) parts.add("少吸 $count 支")
                if (parts.isEmpty()) "今天也照顾好自己" else parts.joinToString("   ·   ")
            }
        }

        views.setTextViewText(R.id.widgetEyebrow, eyebrow)
        views.setTextColor(R.id.widgetEyebrow, accent)
        views.setTextViewText(R.id.widgetTitle, headline)
        views.setTextColor(R.id.widgetTitle, foreground)

        val routeHome = link(context, "home", 3001 + widgetId)
        views.setOnClickPendingIntent(R.id.widgetRoot, routeHome)
        when (layout) {
            R.layout.widget_compact -> {
                views.setTextViewText(R.id.widgetSubtitle, sub)
                views.setTextColor(R.id.widgetSubtitle, muted)
            }
            R.layout.widget_summary -> {
                views.setTextViewText(R.id.widgetSubtitle, sub)
                views.setTextColor(R.id.widgetSubtitle, muted)
                val goalDays = nextMilestoneDays(elapsed / 86400)
                views.setProgressBar(R.id.widgetProgress, 100, (elapsed * 100 / (goalDays * 86400)).toInt().coerceIn(0, 100), false)
                views.setTextViewText(R.id.widgetProgressText, if (privacy || !snapshot.ready) "每一刻都值得被看见" else "向第 $goalDays 天，稳稳走")
                views.setTextColor(R.id.widgetProgressText, muted)
                views.setOnClickPendingIntent(R.id.widgetSummaryAction, link(context, "journal", 3101 + widgetId))
                val actions = if (snapshot.ready && !privacy && showButtons) View.VISIBLE else View.GONE
                views.setViewVisibility(R.id.widgetSummaryAction, actions)
            }
            R.layout.widget_quick -> {
                val actions = if (snapshot.ready && !privacy && showButtons) View.VISIBLE else View.GONE
                views.setViewVisibility(R.id.widgetQuickActions, actions)
                views.setOnClickPendingIntent(R.id.widgetBreath, link(context, "rescue", 3201 + widgetId))
                views.setOnClickPendingIntent(R.id.widgetCheckin, link(context, "journal", 3202 + widgetId))
                if (layout == R.layout.widget_quick) {
                    views.setTextViewText(R.id.widgetTitle, if (snapshot.ready) "此刻，先缓一缓" else headline)
                }
            }
        }
        return views
    }

    private fun nextMilestoneDays(days: Long): Long {
        val marks = longArrayOf(1, 3, 7, 14, 30, 60, 90, 100, 180, 270, 365, 500, 730, 1000, 1095, 1825, 3650, 5475)
        for (mark in marks) if (mark > days) return mark
        return ((days / 365 + 1) * 365)
    }

    fun link(context: Context, route: String, requestCode: Int): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(
            context,
            requestCode,
            Intent(context, MainActivity::class.java).apply {
                this.flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("route", route)
            },
            flags,
        )
    }
}
