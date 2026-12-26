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
        assertEquals(109,c.entries.size)
        assertEquals(36,c.stories.size)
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
}
