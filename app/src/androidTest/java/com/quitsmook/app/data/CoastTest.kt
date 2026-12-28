package com.quitsmook.app.data

import android.content.Context
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.quitsmook.app.widget.WidgetUpdater
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CoastTest {
    private val ctx = ApplicationProvider.getApplicationContext<Context>()
    private val repo = QuitRepository(ctx)
    private val now = repo.nowSec()
    private val date = repo.dateAt(now)

    @Before fun start() {
        repo.resetAll().getOrThrow()
        repo.completeOnboarding(mapOf("quitDateTime" to now-12*86400L,"estimateEnabled" to false)).getOrThrow()
    }

    @After fun reset() { repo.resetAll().getOrThrow() }

    @Test fun estimateIsOptInAndRestorable() {
        val s = repo.loadSnapshot()
        assertFalse(s.estimatesEnabled)
        assertEquals(0L,s.overview.cigarettesAvoided)
        assertFalse(s.badges.any { it.def.key=="moneySaved" && it.unlocked })
        val raw = repo.exportBackupJson()
        repo.saveSettings(mapOf("estimateEnabled" to true,"dailyCigarettes" to 10)).getOrThrow()
        assertEquals(120L,repo.loadSnapshot().overview.cigarettesAvoided)
        repo.importBackup(raw).getOrThrow()
        assertFalse(repo.loadSnapshot().estimatesEnabled)
    }

    @Test fun undoAndSourceLock() {
        val before = repo.loadSnapshot()
        val first = repo.recordDay(date,0).getOrThrow()
        assertTrue(repo.loadSnapshot().freshBadges.any { it.def.key=="longestStreak" })
        val extra = repo.recordDay(date,null,draft=CravingDraft(ts=now,resisted=0,count=2)).getOrThrow()
        assertFalse(first.undo().isSuccess)
        assertTrue(repo.recordDay(date,1).isFailure)
        assertEquals(0,repo.loadSnapshot().overview.totalDays)
        extra.undo().getOrThrow()
        assertEquals(1,repo.loadSnapshot().overview.totalDays)
        assertEquals(before.overview.anchor,repo.loadSnapshot().overview.anchor)
        first.undo().getOrThrow()
        assertNull(repo.getCheckin(date))
        assertFalse(repo.loadSnapshot().badges.any { it.unlocked && it.def.key=="longestStreak" })
    }

    @Test fun dayTotalsDoNotMoveOldEvents() {
        val day=repo.today().minusDays(1)
        val date=day.toString()
        val early=repo.midnight(day)+7200
        repo.recordDay(date,2,early).getOrThrow()
        repo.recordDay(date,3,early+400).getOrThrow()
        repo.recordDay(date,3,note="测试").getOrThrow()
        assertEquals(early+400,repo.loadSnapshot().overview.anchor)
        repo.recordDay(date,2).getOrThrow()
        assertEquals(early,repo.loadSnapshot().overview.anchor)
        assertEquals("测试",repo.getCheckin(date)?.note)
    }

    @Test fun resolvedCravingIsOneEvent() {
        val change = repo.recordDay(date,null,draft=CravingDraft(ts=now,resisted=0,count=1)).getOrThrow()
        assertTrue(repo.loadSnapshot().todaySmoked)
        assertEquals(1,repo.getStats(7).smokedDays)
        change.undo().getOrThrow()
        assertNull(repo.getCheckin(date))
        val win=repo.recordDay(date,null,draft=CravingDraft(ts=now,resisted=1)).getOrThrow()
        repo.setScene(win.craving!!,"饭后").getOrThrow()
        assertEquals("饭后", repo.getCravings().single().mainScene)
        assertEquals(1, repo.getWinsByDay(repo.today()).last())
    }

    @Test fun offlineLibraryAndWidgets() {
        val c=CoastContent.get(ctx)
        assertEquals(117,c.entries.size)
        assertEquals(44,c.stories.size)
        assertEquals(24,c.reactions.size)
        assertTrue(c.reactions.all { it.references.isNotEmpty() })
        assertNull(c.phase(1199))
        assertNotNull(c.phase(1200))
        val snap=repo.loadSnapshot()
        assertEquals(60,snap.badges.size)
        assertEquals(7,WidgetUpdater.providers.size)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            for (provider in WidgetUpdater.providers) {
                val view=WidgetUpdater.render(ctx,repo,snap,-1,provider).apply(ctx,FrameLayout(ctx))
                assertNotNull(view)
            }
        }
    }

    @Test fun onlyPlanDaysCountAsUnmarked() {
        repo.resetAll().getOrThrow()
        repo.completeOnboarding(mapOf("quitDateTime" to now,"estimateEnabled" to false)).getOrThrow()
        val today = repo.today()
        val first = repo.coastWeek(today)
        assertEquals(1,first.active)
        assertEquals(1,first.unmarked)
        assertFalse(first.days.first().inPlan)
        repo.recordDay(today.toString(),0).getOrThrow()
        val marked = repo.coastWeek(today)
        assertEquals(0,marked.unmarked)
        assertEquals(1,marked.clear)
        repo.recordDay(today.toString(),2).getOrThrow()
        val updated = repo.coastWeek(today)
        assertEquals(1,updated.smoked)
        assertEquals(2,updated.days.last().count)
    }

    @Test fun targetsFollowActualBadgeThresholds() {
        val badges=repo.loadSnapshot().badges
        assertEquals(1200L,badges.nextTimeGoal(1199)?.target)
        assertEquals(3600L,badges.nextTimeGoal(1200)?.target)
        assertEquals(2*86400L,badges.nextTimeGoal(86400)?.target)
        assertEquals(5*86400L,badges.nextTimeGoal(3*86400L)?.target)
        assertEquals(10*86400L,badges.nextTimeGoal(7*86400L)?.target)
    }

    @Test fun searchStaysInScopeAndPrioritizesTitles() {
        val data = CoastContent.get(ctx)
        val found = data.search(data.stories,"  饭后  ")
        assertTrue(found.first().title.contains("饭后"))
        assertTrue(data.search(emptyList(),"饭后").isEmpty())
        val one = data.reactions.filter { it.title.contains("失眠") }
        assertEquals(one,data.search(one,"失眠"))
        assertFalse(data.search(data.stories,"睡前").any { it in data.reactions })
        assertEquals(1,data.search(data.stories,"饭后 收尾").size)
    }

    @Test fun contentIsConnectedAndLongTermReadingRotates() {
        val data = CoastContent.get(ctx)
        val all = data.stories + data.timeline + data.topics + data.reactions
        assertEquals(all.size, data.entries.size)
        assertTrue(all.all { it.title.isNotBlank() && it.sections.all { p -> p.second.isNotBlank() } })
        val health = data.timeline + data.topics + data.reactions
        assertEquals(73, health.size)
        assertTrue(health.all { it.references.isNotEmpty() &&
            it.references.all { ref -> ref.substringBefore('\n').isNotBlank() &&
                !java.net.URI(ref.substringAfter('\n')).host.isNullOrBlank() && ref.contains("\nhttps://") } })
        assertTrue(data.timeline.zipWithNext().all { (a,b) -> a.start <= b.start })
        assertTrue(data.reactions.all { it.sections.first().first == "何时求助" &&
            (it.related.isEmpty() || data.entries[it.related] in data.stories) })
        assertTrue(data.reactions.takeLast(4).all { it.related.isEmpty() })
        assertEquals(8, (0L..7).map { data.dailyReading(it).id }.distinct().size)
        val long = Overview(anchor=now-800*86400, savedAt=now)
        assertTrue(data.recommend(long,emptyList()) in data.everyday)
        assertEquals("coast.read.32",data.recommend(long,emptyList(),inCalm=true).id)
    }

    @Test fun calmRoundSurvivesRecreationButNotDifferentAnchors() {
        val snap = repo.loadSnapshot()
        val round = CalmRound(snap.overview.sessionId, now, android.os.SystemClock.elapsedRealtime()+120000L, 2)
        CalmStore(ctx).save(round, snap.overview)
        assertEquals(round, CalmStore(ctx).restore(snap))
        assertNull(CalmStore(ctx).restore(snap.copy(overview=snap.overview.copy(anchor=now))))
        assertNull(CalmStore(ctx).restore(snap))
    }

    @Test fun longPlanCanReturnToSupportWithoutBreakingTimer() {
        repo.resetAll().getOrThrow()
        repo.completeOnboarding(mapOf("quitDateTime" to now-824*86400L, "estimateEnabled" to false)).getOrThrow()
        val initial = repo.loadSnapshot()
        assertTrue(initial.quietHome(now))
        assertEquals(0,initial.overview.totalDays)
        val change = repo.recordDay(date,null,draft=CravingDraft(ts=now,resisted=1,source="coast")).getOrThrow()
        val after = repo.loadSnapshot()
        assertEquals(initial.overview.anchor,after.overview.anchor)
        assertFalse(after.quietHome(now))
        change.undo().getOrThrow()
        assertTrue(repo.loadSnapshot().quietHome(now))
    }

    @Test fun privateWidgetsAtMinimumAndNormalSize() {
        val snap = repo.loadSnapshot().let { it.copy(prefs = it.prefs + ("widgetPrivacy" to "1")) }
        val dp = ctx.resources.displayMetrics.density
        fun exact(n: Int) = android.view.View.MeasureSpec.makeMeasureSpec((n*dp).toInt(),android.view.View.MeasureSpec.EXACTLY)
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            WidgetUpdater.providers.forEachIndexed { index, provider ->
                for (small in listOf(true, false)) {
                    val height = when { index == 2 -> if(small) 46 else 78; small -> 110; else -> 164 }
                    val width = if (index in 1..2) (if(small) 250 else 320) else if(small) 110 else 164
                    val view = WidgetUpdater.render(ctx,repo,snap,-501-index,provider,height,width).apply(ctx,FrameLayout(ctx))
                    view.measure(exact(width),exact(height))
                    view.layout(0,0,view.measuredWidth,view.measuredHeight)
                    fun inspect(v: android.view.View) {
                        if (v.visibility != android.view.View.VISIBLE) return
                        if (v is android.widget.TextView && v.text.isNotEmpty()) {
                            assertTrue(provider.simpleName,v.measuredHeight>0 && v.bottom <= height*dp+1)
                            assertFalse(v.text.toString().contains(Regex("[支烟¥]|挺过|心愿|健康")))
                        }
                        if (v is android.view.ViewGroup) for (i in 0 until v.childCount) inspect(v.getChildAt(i))
                    }
                    inspect(view)
                }
            }
        }
    }
}
