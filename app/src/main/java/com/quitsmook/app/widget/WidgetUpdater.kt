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
import com.quitsmook.app.data.CravingAnalytics
import com.quitsmook.app.data.HealthRecovery
import com.quitsmook.app.data.QuitRepository
import com.quitsmook.app.data.dailyStepFor
import com.quitsmook.app.data.growthStageFor
import com.quitsmook.app.data.nextGrowthStage
import com.quitsmook.app.ui.util.formatMoney
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

/**
 * v3.2 widget engine: five independent providers, real-time Chronometer for
 * timers, event-driven refresh for everything else. No network, no polling
 * service. All values come from the same local repository as the app.
 */
object WidgetUpdater {
    private val providers = listOf(
        CompactWidgetProvider::class.java,
        SummaryWidgetProvider::class.java,
        QuickWidgetProvider::class.java,
        GrowthWidgetProvider::class.java,
        UrgeWidgetProvider::class.java,
    )

    fun updateAll(context: Context, snapshot: AppSnapshot? = null) {
        val manager = AppWidgetManager.getInstance(context)
        val repo = QuitRepository(context)
        val snap = snapshot ?: repo.loadSnapshot(repo.nowSec())
        providers.forEach { provider ->
            val ids = runCatching { manager.getAppWidgetIds(ComponentName(context, provider)) }.getOrDefault(IntArray(0))
            ids.forEach { id ->
                runCatching {
                    val views = when (provider) {
                        CompactWidgetProvider::class.java -> buildCompact(context, repo, snap, id)
                        SummaryWidgetProvider::class.java -> buildSummary(context, repo, snap, id)
                        QuickWidgetProvider::class.java -> buildQuick(context, repo, snap, id)
                        GrowthWidgetProvider::class.java -> buildGrowth(context, repo, snap, id)
                        else -> buildUrge(context, repo, snap, id)
                    }
                    manager.updateAppWidget(id, views)
                }
            }
        }
        WidgetRefreshScheduler.schedule(context)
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

    private fun applyChronometer(views: RemoteViews, id: Int, repo: QuitRepository, snapshot: AppSnapshot, now: Long, base: Long, planned: Boolean) {
        val chronoId = id
        if (!snapshot.ready || base <= 0L) {
            views.setViewVisibility(chronoId, View.GONE)
            return
        }
        views.setViewVisibility(chronoId, View.VISIBLE)
        if (planned) {
            // Chronometer counts down to the future quit moment.
            val remainingMs = (base - now).coerceAtLeast(0L) * 1000L
            views.setChronometer(chronoId, SystemClock.elapsedRealtime() + remainingMs, "%s", true)
            views.setChronometerCountDown(chronoId, true)
        } else {
            val elapsedMs = ((now - base).coerceAtLeast(0L)) * 1000L
            views.setChronometer(chronoId, SystemClock.elapsedRealtime() - elapsedMs, "%s", true)
            views.setChronometerCountDown(chronoId, false)
        }
    }

    private fun dayTitle(elapsed: Long, planned: Boolean, ready: Boolean): String = when {
        !ready -> "QuitSmoke"
        planned -> "准备出发"
        elapsed >= 86400L -> "第 ${elapsed / 86400L} 天"
        else -> "今天起"
    }

    private fun dateText(ts: Long): String =
        Instant.ofEpochSecond(ts).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("M月d日", Locale.CHINA))

    private fun buildCompact(context: Context, repo: QuitRepository, snapshot: AppSnapshot, id: Int): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_compact)
        val now = snapshot.updatedAt.takeIf { it > 0 } ?: repo.nowSec()
        val base = snapshot.overview.anchor
        val planned = base > now
        val elapsed = if (base > 0 && now > base) now - base else 0L
        val ready = snapshot.ready && base > 0
        v.setTextViewText(R.id.widgetTitle, dayTitle(elapsed, planned, ready))
        v.setTextViewText(
            R.id.widgetSubtitle,
            when {
                !ready -> "打开QuitSmoke，开始无烟计划"
                planned -> "从 ${dateText(base)} 出发"
                else -> "从 ${dateText(base)} 起 · ${growthStageFor(repo.updateGrowthPeak(now)).name}"
            },
        )
        applyChronometer(v, R.id.widgetChronometer, repo, snapshot, now, base, planned)
        v.setOnClickPendingIntent(R.id.widgetRoot, openIntent(context, "today", id, 101))
        applyTheme(v, "compact", WidgetConfigStore.isLight(context, id, snapshot))
        return v
    }

    private fun buildSummary(context: Context, repo: QuitRepository, snapshot: AppSnapshot, id: Int): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_summary)
        val now = snapshot.updatedAt.takeIf { it > 0 } ?: repo.nowSec()
        val base = snapshot.overview.anchor
        val planned = base > now
        val elapsed = if (base > 0 && now > base) now - base else 0L
        val ready = snapshot.ready && base > 0
        v.setTextViewText(R.id.widgetTitle, dayTitle(elapsed, planned, ready))
        applyChronometer(v, R.id.widgetChronometer, repo, snapshot, now, base, planned)
        val dataset = HealthRecovery.load(context)
        val next = if (ready && !planned) dataset.nextNode(elapsed) else null
        v.setTextViewText(R.id.widgetHealth, when {
            !ready -> "开始后，显示下一条身体参考"
            planned -> "准备期 · 出发后开始参考"
            next != null -> "${next.timeLabel} · ${next.title}"
            else -> "有明确时间参考的节点已走过"
        })
        val progress = if (next != null) {
            val start = next.startSec ?: 0L
            val end = next.endSec
            val fraction = when {
                end != null && end > start -> ((elapsed - start).toFloat() / (end - start)).coerceIn(0f, 1f)
                elapsed >= start -> 1f
                else -> 0f
            }
            (fraction * 100).toInt().coerceIn(0, 100)
        } else if (ready && !planned) 100 else 0
        v.setProgressBar(R.id.widgetProgress, 100, progress, false)
        val prefs = snapshot.prefs
        val hideMoney = WidgetConfigStore.effectivePrivacy(context, id, snapshot) || prefs["widgetMoney"] == "0"
        val moneyText = if (hideMoney) "金额已隐藏 · 可在小工具设置中显示" else {
            val saved = snapshot.overview.moneySaved
            val avoided = snapshot.overview.cigarettesAvoided
            "预计节省 ${formatMoney(saved, 0)} · 少吸 $avoided 支"
        }
        v.setTextViewText(R.id.widgetMoney, if (ready) moneyText else "纯离线 · 无账号 · 本机数据")
        v.setOnClickPendingIntent(R.id.widgetRefresh, broadcast(context, WidgetActionReceiver.ACTION_REFRESH, id, 201))
        v.setOnClickPendingIntent(R.id.widgetRoot, openIntent(context, "change", id, 202))
        applyTheme(v, "summary", WidgetConfigStore.isLight(context, id, snapshot))
        return v
    }

    private fun buildQuick(context: Context, repo: QuitRepository, snapshot: AppSnapshot, id: Int): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_quick)
        val today = repo.today(repo.nowSec())
        val todayRecord = repo.getCheckin(today.toString())
        v.setTextViewText(R.id.widgetCheckin, if (todayRecord != null) "今天已记 ✓" else "今天没抽")
        v.setOnClickPendingIntent(R.id.widgetBreath, openIntent(context, "craving", id, 301))
        v.setOnClickPendingIntent(R.id.widgetCheckin, broadcast(context, WidgetActionReceiver.ACTION_QUICK_CHECKIN, id, 302))
        v.setOnClickPendingIntent(R.id.widgetRoot, openIntent(context, "today", id, 303))
        applyTheme(v, "quick", WidgetConfigStore.isLight(context, id, snapshot))
        return v
    }

    private fun buildGrowth(context: Context, repo: QuitRepository, snapshot: AppSnapshot, id: Int): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_growth)
        val now = snapshot.updatedAt.takeIf { it > 0 } ?: repo.nowSec()
        val stage = growthStageFor(repo.updateGrowthPeak(now))
        val nextStage = nextGrowthStage(repo.updateGrowthPeak(now))
        v.setTextViewText(R.id.widgetGrowthStage, "🌱 ${stage.name} · 第 ${stage.index + 1} 阶段")
        v.setTextViewText(R.id.widgetGrowthStageCount, "已走过 ${stage.index + 1}/9 个阶段")
        val today = repo.today(now)
        val privacy = WidgetConfigStore.effectivePrivacy(context, id, snapshot)
        val stepIndex = repo.v3Get("dailyStepIndex.$today", "0").toIntOrNull() ?: 0
        val stepState = repo.v3Get("dailyStep.$today", "")
        if (privacy) {
            v.setTextViewText(R.id.widgetGrowthTitle, "今日一小步 · 隐私已开启")
            v.setTextViewText(R.id.widgetGrowthTip, "在应用内查看今天的一小步。")
        } else {
            v.setTextViewText(R.id.widgetGrowthTitle, when (stepState) {
                "done" -> "今日一小步 · 已做过"
                "skipped" -> "今日一小步 · 今天先不做"
                else -> "今日一小步"
            })
            v.setTextViewText(R.id.widgetGrowthTip, if (stepState == "done") "今天又多了一片叶子。" else if (stepState == "skipped") "想起时再做也行。" else dailyStepFor(today, stepIndex))
        }
        val goal = repo.getGoals().firstOrNull { !it.isDone }
        val wishPct = ((goal?.progress ?: 0f) * 100).toInt().coerceIn(0, 100)
        v.setTextViewText(R.id.widgetGrowthWish, if (goal == null) "现在的心愿 · 还没有选择" else "现在的心愿 · 已攒到 $wishPct%")
        v.setProgressBar(R.id.widgetGrowthWishProgress, 100, if (goal == null) 0 else wishPct, false)
        v.setTextViewText(R.id.widgetGrowthFooter, if (nextStage != null) "下一阶段 · ${nextStage.name}（还差 ${nextStage.minDays - repo.updateGrowthPeak(now)} 个无烟日）" else "九个阶段都已走过，树继续常青")
        v.setOnClickPendingIntent(R.id.widgetRoot, openIntent(context, "change", id, 401))
        applyTheme(v, "growth", WidgetConfigStore.isLight(context, id, snapshot))
        return v
    }

    private fun buildUrge(context: Context, repo: QuitRepository, snapshot: AppSnapshot, id: Int): RemoteViews {
        val v = RemoteViews(context.packageName, R.layout.widget_urge)
        val today = repo.today(repo.nowSec())
        val items = repo.getCravings(1000).filter { it.date >= today.minusDays(6).toString() }
        val resisted = items.count { it.resisted == 1 }
        val known = items.count { it.resisted == 0 || it.resisted == 1 }
        val privacy = WidgetConfigStore.effectivePrivacy(context, id, snapshot)
        v.setTextViewText(R.id.widgetUrgeTitle, if (items.isEmpty()) "本周还没有烟瘾" else "${items.size} 次记录 · 扛过 $resisted 次")
        v.setTextViewText(R.id.widgetUrgeStats, when {
            items.isEmpty() -> "记下这次，慢慢看清它"
            known >= 3 -> {
                val rate = (100.0 * resisted / known).toInt()
                if (privacy) "抵抗率 $rate% · 明细已隐藏" else {
                    val scene = CravingAnalytics.sceneStats(items).firstOrNull()?.scene
                    "抵抗率 $rate%" + (scene?.let { " · 最常见：$it" } ?: "")
                }
            }
            else -> "有结果的记录还少，先继续记"
        })
        v.setOnClickPendingIntent(R.id.widgetUrgeAction, openIntent(context, "craving", id, 501))
        v.setOnClickPendingIntent(R.id.widgetRoot, openIntent(context, "stats", id, 502))
        applyTheme(v, "urge", WidgetConfigStore.isLight(context, id, snapshot))
        return v
    }

    private val INK = 0xFF173D33.toInt()
    private val MUTED = 0xFF5F7267.toInt()
    private val ACCENT = 0xFFB4532E.toInt()

    /** Light-theme colors for the same compact layouts. Dark is the XML default. */
    private fun applyTheme(v: RemoteViews, kind: String, light: Boolean) {
        if (!light) return
        v.setInt(R.id.widgetRoot, "setBackgroundResource", R.drawable.widget_bg_light)
        when (kind) {
            "compact" -> {
                v.setTextColor(R.id.widgetEyebrow, ACCENT)
                v.setTextColor(R.id.widgetTitle, INK)
                v.setTextColor(R.id.widgetChronometer, INK)
                v.setTextColor(R.id.widgetSubtitle, MUTED)
            }
            "summary" -> {
                v.setTextColor(R.id.widgetEyebrow, ACCENT)
                v.setTextColor(R.id.widgetRefresh, ACCENT)
                v.setTextColor(R.id.widgetTitle, INK)
                v.setTextColor(R.id.widgetChronometer, INK)
                v.setTextColor(R.id.widgetHealth, INK)
                v.setTextColor(R.id.widgetMoney, MUTED)
            }
            "quick" -> {
                v.setTextColor(R.id.widgetTitle, INK)
                v.setTextColor(R.id.widgetBreath, INK)
                v.setInt(R.id.widgetCheckin, "setBackgroundResource", R.drawable.widget_pill_ghost_light)
                v.setTextColor(R.id.widgetCheckin, INK)
            }
            "growth" -> {
                v.setTextColor(R.id.widgetGrowthStage, INK)
                v.setTextColor(R.id.widgetGrowthStageCount, ACCENT)
                v.setTextColor(R.id.widgetGrowthTitle, ACCENT)
                v.setTextColor(R.id.widgetGrowthTip, INK)
                v.setTextColor(R.id.widgetGrowthWish, MUTED)
                v.setTextColor(R.id.widgetGrowthFooter, MUTED)
                v.setTextColor(R.id.widgetGrowthEncourage, ACCENT)
            }
            "urge" -> {
                v.setTextColor(R.id.widgetUrgeEyebrow, ACCENT)
                v.setTextColor(R.id.widgetUrgeTitle, INK)
                v.setTextColor(R.id.widgetUrgeStats, MUTED)
                v.setTextColor(R.id.widgetUrgeAction, INK)
            }
        }
    }
}

object WidgetLinks {
    fun activity(context: Context, route: String): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = "com.quitsmook.app.OPEN.$route"
            putExtra("route", route)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(context, route.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

val widgetProviderClasses = listOf(
    CompactWidgetProvider::class.java,
    SummaryWidgetProvider::class.java,
    QuickWidgetProvider::class.java,
    GrowthWidgetProvider::class.java,
    UrgeWidgetProvider::class.java,
)
